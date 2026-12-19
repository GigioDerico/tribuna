package io.github.gigioderico.tribuna.align

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class AlignerRetomadaTest {
    private val t01 = TestTexts.tokens("T01")
    private val presets = listOf(AlignPresets.conservador, AlignPresets.normal, AlignPresets.agil)
    private val perfisDoApp = PerfisDoApp.todos.values

    /** Palavras sorteadas com semente fixa, todas diferentes e não comuns. */
    private fun roteiroSemRepeticao(
        size: Int,
        fraseEm: Set<Int>,
    ): List<Token> {
        val random = Random(10)
        return List(size) { i ->
            val word = String(CharArray(10) { 'a' + random.nextInt(26) })
            Token(i, i..i, listOf(listOf(word)), 1f, sentenceStart = i in fraseEm)
        }
    }

    private fun falaTerminandoEm(
        tokens: List<Token>,
        end: Int,
    ): List<String> = Speech.of(tokens, end - 3, end + 1).map { it.word }

    @Test
    fun fimDoRoteiroNaoMoveOCursorMesmoComCorrespondenciaRepetida() {
        val start = t01.size / 2
        val ending = Speech.of(t01, t01.size - 5, t01.size).map { it.word }
        for (params in presets) {
            val aligner = Aligner(t01, params)
            var state = aligner.reposition(start)
            repeat(3) {
                state = aligner.advance(state, ending)
                assertEquals(params.toString(), start, state.cursor)
                assertEquals(start, state.highWater)
                assertEquals(Move.Stay, state.lastMove)
            }
        }
    }

    @Test
    fun finalDistanteComPalavrasComunsNaoMoveOCursorDuranteAcompanhamento() {
        val params = AlignParams(k = 2, window = 45, shortThreshold = 0.55, longThreshold = 0.82)
        val ending = Speech.of(t01, t01.size - 5, t01.size).map { it.word }
        for (start in listOf(14, 160)) {
            val aligner = Aligner(t01, params)
            var state = aligner.reposition(start)
            val tail = Speech.of(t01, start - 1, start + 1).map { it.word }.toMutableList()
            tail += ending.first()
            state = aligner.advance(state, tail)
            assertEquals(start, state.cursor)
            for (word in ending.drop(1)) {
                tail += word
                state = aligner.advance(state, tail)
                assertEquals(start, state.cursor)
                assertEquals(start, state.highWater)
            }
        }
    }

    @Test
    fun aposFalhaUmaPalavraIsoladaNaoMoveOCursor() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema")
        for (params in presets) {
            val aligner = Aligner(t01, params)
            val lost = aligner.advance(aligner.reposition(start), List(params.k) { "[unk]" })
            for (heard in listOf(listOf("problema"), List(3) { "[unk]" } + "problema")) {
                val after = aligner.advance(lost, heard)
                assertEquals(start, after.cursor)
                assertEquals(start, after.highWater)
                assertEquals(Move.Stay, after.lastMove)
            }
        }
    }

    /** AC6: k palavras na frase seguinte, terminando até no quinto token à frente. Só palavras comuns esperam (AC7). */
    @Test
    fun aposFalhaKPalavrasPertoRetomamNaFraseSeguinte() {
        for (params in presets + perfisDoApp) {
            for (end in listOf(10 + params.k, 15)) {
                val tokens = roteiroSemRepeticao(size = 100, fraseEm = setOf(0, 11))
                val aligner = Aligner(tokens, params)
                val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })
                val after = aligner.advance(lost, falaTerminandoEm(tokens, end).takeLast(params.k))
                assertEquals("$params até $end", end, after.cursor)
                assertEquals(end, after.highWater)
                assertEquals(Move.Recovery, after.lastMove)

                val comuns = listOf("e", "o", "que", "de").take(params.k)
                val soComuns =
                    tokens.map {
                        val posicao = it.index - (end - params.k + 1)
                        if (posicao in comuns.indices) it.copy(spoken = listOf(listOf(comuns[posicao])), weight = 0.5f) else it
                    }
                val parado = Aligner(soComuns, params).advance(lost, comuns)
                assertEquals("$params comuns até $end", 10, parado.cursor)
                assertEquals(Move.Stay, parado.lastMove)
            }
        }
    }

    /** A busca até W começa em highWater − 3: a mesma sequência um token abaixo não move o cursor. */
    @Test
    fun aposFalhaRetomadaNaoRecuaAlemDeHighWaterMenos3() {
        for (params in perfisDoApp) {
            val tokens = roteiroSemRepeticao(size = 100, fraseEm = setOf(0))
            val aligner = Aligner(tokens, params)
            val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })
            assertEquals(7, aligner.advance(lost, falaTerminandoEm(tokens, 7)).cursor)
            assertEquals(10, aligner.advance(lost, falaTerminandoEm(tokens, 6)).cursor)
        }
    }

    /** AC5: a última palavra ouvida está exatamente em cursor + W; um token além, nem repetindo três vezes. */
    @Test
    fun aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem() {
        for (params in perfisDoApp) {
            val tokens = roteiroSemRepeticao(size = 100, fraseEm = setOf(0, 20, 30))
            val aligner = Aligner(tokens, params)
            val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })

            val noLimite = aligner.advance(lost, falaTerminandoEm(tokens, 10 + params.window))
            assertEquals(10 + params.window, noLimite.cursor)
            assertEquals(Move.Recovery, noLimite.lastMove)

            var alem = lost
            repeat(3) {
                alem = aligner.advance(alem, falaTerminandoEm(tokens, 11 + params.window))
                assertEquals(10, alem.cursor)
                assertEquals(10, alem.highWater)
                assertEquals(Move.Stay, alem.lastMove)
            }
        }
    }

    /** AC5 e AC7: até W o mínimo é de quatro palavras. Três exatas de trecho único, além de 5 tokens, esperam; a quarta retoma. */
    @Test
    fun aposFalhaTresPalavrasExatasAteWNaoRetomamEQuartaRetoma() {
        for (params in perfisDoApp) {
            val tokens = roteiroSemRepeticao(size = 100, fraseEm = setOf(0, 20))
            val aligner = Aligner(tokens, params)
            val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })
            val quatro = falaTerminandoEm(tokens, 20)

            val tres = aligner.advance(lost, quatro.takeLast(3))
            assertEquals("$params, três palavras", 10, tres.cursor)
            assertEquals(10, tres.highWater)
            assertEquals(Move.Stay, tres.lastMove)

            val retomada = aligner.advance(tres, quatro)
            assertEquals("$params, quatro palavras", 20, retomada.cursor)
            assertEquals(Move.Recovery, retomada.lastMove)
        }
    }

    /** AC7: a mesma sequência de quatro palavras duas vezes até W não decide; a única cópia decide. */
    @Test
    fun aposFalhaSequenciaRepetidaAteWMantemOCursor() {
        for (params in perfisDoApp) {
            val unico = roteiroSemRepeticao(size = 100, fraseEm = setOf(0))
            val repetido = unico.map { if (it.index in 27..30) it.copy(spoken = unico[it.index - 10].spoken) else it }
            val heard = falaTerminandoEm(unico, 20)
            for ((tokens, esperado) in listOf(unico to 20, repetido to 10)) {
                val aligner = Aligner(tokens, params)
                val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })
                assertEquals(esperado, aligner.advance(lost, heard).cursor)
            }
        }
    }

    /** AC7 e TRD §Alinhamento 4: até W são precisas duas palavras não comuns; com uma só, o cursor espera. */
    @Test
    fun aposFalhaPalavrasComunsNaoRetomamAteW() {
        val comuns = listOf("e", "o", "que", "de")
        for (params in perfisDoApp) {
            for ((distintivas, esperado) in listOf(0 to 10, 1 to 10, 2 to 30)) {
                val base = roteiroSemRepeticao(size = 100, fraseEm = setOf(0))
                val tokens =
                    base.map {
                        val posicao = it.index - 27
                        if (posicao in 0 until 4 - distintivas) it.copy(spoken = listOf(listOf(comuns[posicao])), weight = 0.5f) else it
                    }
                val aligner = Aligner(tokens, params)
                val lost = aligner.advance(aligner.reposition(10), List(params.k) { "[unk]" })
                assertEquals("$params, $distintivas distintivas", esperado, aligner.advance(lost, falaTerminandoEm(tokens, 30)).cursor)
            }
        }
    }

    @Test
    fun falaContinuaCruzaAFronteiraEntreFrases() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema") + 7
        assertTrue(t01[start + 1].sentenceStart)
        for (params in presets) {
            val aligner = Aligner(t01, params)
            val batch = Speech.of(t01, start + 2 - params.k, start + 2).map { it.word }
            val continued = aligner.advance(aligner.reposition(start), batch)
            assertEquals(start + 1, continued.cursor)
        }
    }

    @Test
    fun releituraClaraDaFraseAtualConfirmaOCursorAntesDeCruzarPontuacao() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema") + 7
        val aligner = Aligner(t01, AlignPresets.normal)
        val lost = aligner.advance(aligner.reposition(start), List(4) { "[unk]" })
        val replayed = Speech.of(t01, start - 3, start + 1).map { it.word }
        val confirmed = aligner.advance(lost, replayed)
        assertEquals(start, confirmed.cursor)
        assertEquals(0, confirmed.missStreak)
        val next = aligner.advance(confirmed, replayed + Speech.of(t01, start + 1, start + 2).single().word)
        assertEquals(start + 1, next.cursor)
    }

    @Test
    fun palavraRepetidaNaMesmaFraseMantemOCursor() {
        val tokens = TestTexts.tokens("T03")
        val start = Speech.indexOf(tokens, "Talvez pouco talvez muito")
        val aligner = Aligner(tokens, AlignPresets.normal)
        val lost = aligner.advance(aligner.reposition(start + 1), List(4) { "[unk]" })
        val repeated = aligner.advance(lost, listOf("talvez"))
        assertEquals(start + 1, repeated.cursor)
        assertEquals(Move.Stay, repeated.lastMove)
    }

    @Test
    fun sequenciaIdenticaEmDuasFrasesProximasMantemOCursor() {
        val tokens = TestTexts.tokens("L30")
        val params = AlignParams(k = 2, window = 45, shortThreshold = 0.55, longThreshold = 0.82)
        val start = Speech.indexOf(tokens, "e o motivo nao o motivo")
        assertTrue(tokens[start + 3].sentenceStart)
        val aligner = Aligner(tokens, params)
        val lost = aligner.advance(aligner.reposition(start), listOf("[unk]", "[unk]"))
        val ambiguous = aligner.advance(lost, listOf("o", "motivo"))
        assertEquals(start, ambiguous.cursor)
        assertEquals(Move.Stay, ambiguous.lastMove)
    }

    @Test
    fun palavraIsoladaAtrasDoCursorNaoRetomaALeitura() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema") + 7
        val aligner = Aligner(t01, AlignPresets.normal)
        val lost = aligner.advance(aligner.reposition(start), List(4) { "[unk]" })
        val previous = aligner.advance(lost, listOf("problema"))
        assertEquals(start, previous.cursor)
        assertEquals(Move.Stay, previous.lastMove)
    }
}
