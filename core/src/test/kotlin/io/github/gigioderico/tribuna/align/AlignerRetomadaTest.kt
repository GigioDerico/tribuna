package io.github.gigioderico.tribuna.align

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlignerRetomadaTest {
    private val t01 = TestTexts.tokens("T01")
    private val presets = listOf(AlignPresets.conservador, AlignPresets.normal, AlignPresets.agil)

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
    fun aposFalhaUmaPalavraDaMesmaFraseRetomaALeitura() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema")
        for (params in presets) {
            val aligner = Aligner(t01, params)
            val lost = aligner.advance(aligner.reposition(start), List(params.k) { "[unk]" })
            val resumed = aligner.advance(lost, listOf("problema"))
            assertEquals(start + 4, resumed.cursor)
            assertEquals(start + 4, resumed.highWater)
            assertEquals(Move.Recovery, resumed.lastMove)
        }
    }

    @Test
    fun aposFalhaOutraFraseProximaDependeDeToque() {
        val start = Speech.indexOf(t01, "Damos conselhos para um problema") + 7
        val next = start + 1
        assertTrue(t01[next].sentenceStart)
        for (params in presets) {
            val aligner = Aligner(t01, params)
            val lost = aligner.advance(aligner.reposition(start), List(params.k) { "[unk]" })
            val batch = Speech.of(t01, next, next + params.k).map { it.word }
            val after = aligner.advance(lost, batch)
            assertEquals(start, after.cursor)
            assertEquals(start, after.highWater)
            assertEquals(Move.Stay, after.lastMove)

            val touched = aligner.reposition(next)
            assertEquals(next + params.k - 1, aligner.advance(touched, batch).cursor)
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
