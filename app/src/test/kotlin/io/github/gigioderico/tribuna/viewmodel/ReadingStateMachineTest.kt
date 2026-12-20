package io.github.gigioderico.tribuna.viewmodel

import io.github.gigioderico.tribuna.data.ScrollMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingStateMachineTest {
    @Test
    fun start_fromIdleInVoiceMode_startsCaptureAndSession() {
        val result =
            ReadingStateMachine.transition(
                currentPhase = ReadingPhase.Idle,
                currentMode = ScrollMode.Voice,
                event = ReadingEvent.Start(tokenIndex = 0),
            )

        assertEquals(ReadingPhase.Reading, result.newPhase)
        assertEquals(ScrollMode.Voice, result.newMode)
        assertTrue(result.sideEffects.contains(SideEffect.StartCapture))
        assertTrue(result.sideEffects.contains(SideEffect.BeginSession))
    }

    @Test
    fun start_fromFinished_resetsPositionBeforeOpeningTheMicrophone() {
        val voice = ReadingStateMachine.transition(ReadingPhase.Finished(0L), ScrollMode.Voice, ReadingEvent.Start(tokenIndex = 0))
        assertEquals(ReadingPhase.Reading, voice.newPhase)
        assertEquals(
            listOf(SideEffect.ResetPosition(0), SideEffect.StartCapture, SideEffect.BeginSession),
            voice.sideEffects,
        )

        val constant = ReadingStateMachine.transition(ReadingPhase.Idle, ScrollMode.Constant, ReadingEvent.Start(tokenIndex = 7))
        assertEquals(listOf(SideEffect.ResetPosition(7)), constant.sideEffects)
    }

    @Test
    fun pause_fromReadingInVoiceMode_pausesAndEndsSession() {
        val result =
            ReadingStateMachine.transition(
                currentPhase = ReadingPhase.Reading,
                currentMode = ScrollMode.Voice,
                event = ReadingEvent.Pause,
            )

        assertEquals(ReadingPhase.Paused, result.newPhase)
        assertTrue(result.sideEffects.contains(SideEffect.EndSession))
    }

    @Test
    fun resume_fromPausedInVoiceMode_resumesAndStartsSession() {
        val result =
            ReadingStateMachine.transition(
                currentPhase = ReadingPhase.Paused,
                currentMode = ScrollMode.Voice,
                event = ReadingEvent.Resume,
            )

        assertEquals(ReadingPhase.Reading, result.newPhase)
        assertTrue(result.sideEffects.contains(SideEffect.BeginSession))
    }

    @Test
    fun reposition_inReading_resetsPositionAndRestartsSession() {
        val result =
            ReadingStateMachine.transition(
                currentPhase = ReadingPhase.Reading,
                currentMode = ScrollMode.Voice,
                event = ReadingEvent.Reposition(tokenIndex = 5),
            )

        assertEquals(ReadingPhase.Reading, result.newPhase)
        assertTrue(result.sideEffects.contains(SideEffect.EndSession))
        assertTrue(result.sideEffects.contains(SideEffect.ResetPosition(5)))
        assertTrue(result.sideEffects.contains(SideEffect.BeginSession))
    }

    @Test
    fun background_whenReading_pausesAndStopsCapture() {
        val result =
            ReadingStateMachine.transition(
                currentPhase = ReadingPhase.Reading,
                currentMode = ScrollMode.Voice,
                event = ReadingEvent.BackgroundChanged(isBackground = true),
            )

        assertEquals(ReadingPhase.Paused, result.newPhase)
        assertTrue(result.sideEffects.contains(SideEffect.EndSession))
        assertTrue(result.sideEffects.contains(SideEffect.StopCapture))
    }

    // ------------------------------------------------------------ 0012: troca de modo na pausa e Encerrar

    private fun troca(
        phase: ReadingPhase,
        mode: ScrollMode,
        event: ReadingEvent,
    ) = ReadingStateMachine.transition(phase, mode, event)

    @Test
    fun modeChanged_voiceToConstantInPaused_stopsCaptureWithoutOpeningAnything() {
        val result = troca(ReadingPhase.Paused, ScrollMode.Voice, ReadingEvent.ModeChanged(ScrollMode.Constant, cursor = 9))

        assertEquals(ReadingPhase.Paused, result.newPhase)
        assertEquals(ScrollMode.Constant, result.newMode)
        assertTrue(result.sideEffects.contains(SideEffect.StopCapture))
        assertFalse(result.sideEffects.contains(SideEffect.BeginSession))
        assertFalse(result.sideEffects.contains(SideEffect.StartCapture))
    }

    @Test
    fun modeChanged_constantToVoiceInPaused_repositionsBeforeOpeningTheMicrophone() {
        val result = troca(ReadingPhase.Paused, ScrollMode.Constant, ReadingEvent.ModeChanged(ScrollMode.Voice, cursor = 12))

        assertEquals(ReadingPhase.Paused, result.newPhase)
        assertEquals(ScrollMode.Voice, result.newMode)
        assertEquals(listOf(SideEffect.ResetPosition(12), SideEffect.StartCapture), result.sideEffects)
    }

    @Test
    fun modeChanged_toTheCurrentMode_hasNoEffect() {
        for (phase in listOf(ReadingPhase.Paused, ReadingPhase.Idle)) {
            for (mode in ScrollMode.entries) {
                val result = troca(phase, mode, ReadingEvent.ModeChanged(mode, cursor = 5))
                assertEquals("$phase $mode", phase, result.newPhase)
                assertEquals("$phase $mode", mode, result.newMode)
                assertEquals("$phase $mode", emptyList<SideEffect>(), result.sideEffects)
            }
        }
    }

    @Test
    fun modeChanged_inIdle_changesTheModeWithoutTouchingTheMicrophone() {
        val toVoice = troca(ReadingPhase.Idle, ScrollMode.Constant, ReadingEvent.ModeChanged(ScrollMode.Voice, cursor = 4))
        assertEquals(ReadingPhase.Idle, toVoice.newPhase)
        assertEquals(ScrollMode.Voice, toVoice.newMode)
        assertEquals(emptyList<SideEffect>(), toVoice.sideEffects)

        val toConstant = troca(ReadingPhase.Idle, ScrollMode.Voice, ReadingEvent.ModeChanged(ScrollMode.Constant, cursor = 4))
        assertEquals(ReadingPhase.Idle, toConstant.newPhase)
        assertEquals(ScrollMode.Constant, toConstant.newMode)
        assertEquals(emptyList<SideEffect>(), toConstant.sideEffects)
    }

    @Test
    fun modeChanged_inFinished_isIgnored() {
        for (mode in ScrollMode.entries) {
            val other = if (mode == ScrollMode.Voice) ScrollMode.Constant else ScrollMode.Voice
            val result = troca(ReadingPhase.Finished(0L), mode, ReadingEvent.ModeChanged(other, cursor = 3))
            assertEquals(ReadingPhase.Finished(0L), result.newPhase)
            assertEquals(mode, result.newMode)
            assertEquals(emptyList<SideEffect>(), result.sideEffects)
        }
    }

    @Test
    fun end_closesSessionAndCaptureInBothModes() {
        for (phase in listOf(ReadingPhase.Reading, ReadingPhase.Paused, ReadingPhase.Finished(0L))) {
            for (mode in ScrollMode.entries) {
                val result = troca(phase, mode, ReadingEvent.End)
                assertEquals("$phase $mode", ReadingPhase.Idle, result.newPhase)
                assertEquals("$phase $mode", mode, result.newMode)
                assertEquals("$phase $mode", listOf(SideEffect.EndSession, SideEffect.StopCapture), result.sideEffects)
            }
        }
    }
}
