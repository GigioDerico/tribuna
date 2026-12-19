package io.github.gigioderico.tribuna.align

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Parâmetros que o app usa. Cópia de `PrompterViewModel.resolveSensitivityParams`, que o `:core` não enxerga;
 * `PrompterInicioEFimTest.parametrosDoAppSaoOsDaReproducao` trava os mesmos valores do outro lado (OPR-063).
 */
object PerfisDoApp {
    val todos =
        mapOf(
            "Conservador" to AlignParams(k = 3, window = 30, shortThreshold = 0.65, longThreshold = 0.88),
            "Normal" to AlignParams(k = 2, window = 45, shortThreshold = 0.55, longThreshold = 0.82),
            "Ágil" to AlignParams(k = 2, window = 60, shortThreshold = 0.50, longThreshold = 0.78),
        )
}

/**
 * Reprodução de transcrições reais do Vosk sobre T01 a T10 lidos por voz sintética (spec 0010, AC1 a AC4).
 * Uma chamada de advance por palavra confirmada e cauda de max(k, 4), como no PrompterViewModel.
 * Os números são piso: resultado melhor troca o número; pior reprova.
 */
class ReproducaoVoskTest {
    private class Piso(
        val leiturasCompletas: Int,
        val falhasAceitas: Set<String>,
        val paradaMaxima: Int,
        val alheiosAcimaDe5: Int,
        val maiorAlheio: Int,
    )

    private class Resultado(
        val cursor: Int,
        val deslocamento: Int,
        val parada: Int,
        val menorFolga: Int,
    )

    private val pisos =
        mapOf(
            "Conservador" to Piso(29, setOf("T04-snr8"), 123, 0, 4),
            "Normal" to Piso(30, emptySet(), 98, 14, 27),
            "Ágil" to Piso(30, emptySet(), 98, 18, 27),
        )

    private val arquivos: List<File> by lazy {
        val dir = File(System.getProperty("tribuna.eventos") ?: error("propriedade tribuna.eventos ausente: rode pelo Gradle"))
        dir.listFiles { file -> file.extension == "txt" }!!.sortedBy { it.name }
    }
    private val textos = (1..10).map { "T%02d".format(it) }.associateWith(TestTexts::tokens)

    @Test
    fun entrada_temOsTrintaArquivos() {
        val esperados = textos.keys.flatMap { texto -> listOf("limpo", "snr15", "snr8").map { "$texto-$it" } }
        assertEquals(esperados.sorted(), arquivos.map { it.nameWithoutExtension }.sorted())
        assertTrue(arquivos.all { it.readLines().size > 100 })
    }

    @Test
    fun leitura_chegaAoFimSemParadaLonga() {
        for ((perfil, params) in PerfisDoApp.todos) {
            val piso = pisos.getValue(perfil)
            val resultados =
                arquivos.associate { arquivo ->
                    val tokens = textos.getValue(arquivo.name.take(3))
                    arquivo.nameWithoutExtension to (tokens to reproduz(tokens, params, arquivo, inicio = 0, prefixo = false))
                }
            val falhas = resultados.filterValues { (tokens, r) -> r.cursor < 0.98 * tokens.lastIndex }.keys
            val parada = resultados.filterKeys { it !in piso.falhasAceitas }.values.maxOf { it.second.parada }
            println("0010 leitura $perfil: ${resultados.size - falhas.size}/${resultados.size}, falhas $falhas, parada $parada eventos")
            assertEquals(perfil, piso.falhasAceitas, falhas)
            assertEquals(perfil, piso.leiturasCompletas, resultados.size - falhas.size)
            assertTrue("$perfil parada $parada", parada <= piso.paradaMaxima)
            assertTrue(perfil, resultados.values.all { it.second.menorFolga >= -3 })
        }
    }

    @Test
    fun falaAlheia_temSaltoLimitado() {
        for ((perfil, params) in PerfisDoApp.todos) {
            val piso = pisos.getValue(perfil)
            val casos = mutableListOf<Resultado>()
            for (roteiro in listOf("T01", "T02", "T03", "T09")) {
                val tokens = textos.getValue(roteiro)
                for (arquivo in arquivos) {
                    val outro = arquivo.name.take(3)
                    // T04 a T08 e T10 são variações do T01: não são fala alheia para ele.
                    if (outro == roteiro || (roteiro == "T01" && outro !in setOf("T02", "T03", "T09"))) continue
                    for (divisor in listOf(4, 2)) {
                        val r = reproduz(tokens, params, arquivo, inicio = tokens.size / divisor, prefixo = true)
                        assertTrue("$perfil $roteiro<-${arquivo.name}@$divisor chegou ao fim", r.cursor < tokens.lastIndex)
                        casos += r
                    }
                }
            }
            val acima = casos.count { it.deslocamento > 5 }
            val maior = casos.maxOf { it.deslocamento }
            val menor = casos.minOf { it.deslocamento }
            println("0010 alheio $perfil: $acima/${casos.size} acima de 5, maior $maior, menor $menor")
            assertEquals(180, casos.size)
            assertTrue("$perfil acima de 5: $acima", acima <= piso.alheiosAcimaDe5)
            assertTrue("$perfil maior: $maior", maior <= piso.maiorAlheio)
            assertTrue("$perfil menor: $menor", menor >= -3)
            assertTrue(perfil, casos.all { it.menorFolga >= -3 })
        }
    }

    /** Com [prefixo], o roteiro é falado até [inicio] antes da fala alheia, e o deslocamento conta dali. */
    private fun reproduz(
        tokens: List<Token>,
        params: AlignParams,
        arquivo: File,
        inicio: Int,
        prefixo: Boolean,
    ): Resultado {
        val aligner = Aligner(tokens, params)
        val reconciler = PartialReconciler()
        val tail = ArrayDeque<String>()
        var state = aligner.reposition(inicio)
        var menorFolga = 0

        fun ouve(word: String) {
            tail.addLast(word)
            while (tail.size > maxOf(params.k, AlignConstants.RECOVERY_WORDS)) tail.removeFirst()
            val highWater = state.highWater
            state = aligner.advance(state, tail.toList())
            menorFolga = minOf(menorFolga, state.cursor - highWater)
        }

        if (prefixo) Speech.of(tokens, inicio - 3, inicio + 1).forEach { ouve(it.word) }
        val base = state.cursor
        var ultimoMovimento = 0
        var parada = 0
        val eventos = arquivo.readLines()
        eventos.forEachIndexed { i, evento ->
            val words = evento.drop(2).split(' ').filter { it.isNotEmpty() }
            val before = state.cursor
            (if (evento.startsWith("F")) reconciler.onFinal(words) else reconciler.onPartial(words)).forEach(::ouve)
            if (state.cursor != before) {
                parada = maxOf(parada, i - ultimoMovimento)
                ultimoMovimento = i
            }
        }
        return Resultado(state.cursor, state.cursor - base, maxOf(parada, eventos.size - ultimoMovimento), menorFolga)
    }
}
