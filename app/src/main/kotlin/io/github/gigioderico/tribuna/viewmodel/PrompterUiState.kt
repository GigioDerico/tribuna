package io.github.gigioderico.tribuna.viewmodel

import io.github.gigioderico.tribuna.align.Token
import io.github.gigioderico.tribuna.data.ScrollMode

enum class TimeWarning {
    None,
    FiveMin,
    OneMin,
}

sealed interface ReadingPhase {
    data object Idle : ReadingPhase

    data class Countdown(
        val secondsLeft: Int,
    ) : ReadingPhase

    data object Reading : ReadingPhase

    data object Paused : ReadingPhase

    data class Finished(
        val totalMs: Long,
    ) : ReadingPhase
}

data class PrompterUiState(
    val text: String = "",
    val tokens: List<Token> = emptyList(),
    val cursor: Int = 0,
    val phase: ReadingPhase = ReadingPhase.Idle,
    val mode: ScrollMode = ScrollMode.Voice,
    val elapsedMs: Long = 0L,
    val targetMs: Long? = null,
    val warning: TimeWarning = TimeWarning.None,
    val micLevel: Float = 0f,
    val micAvailable: Boolean = false,
)

/**
 * Verdadeiro quando o preparo do reconhecimento de voz falhou: leitura parada, modo Voz e motor
 * sem microfone disponível. A falha de captura não entra aqui, porque ela leva a leitura a
 * `Paused`. Derivada de campos existentes, sem alterar a `data class` (spec 0010, AC12).
 */
val PrompterUiState.voicePrepareFailed: Boolean
    get() = phase is ReadingPhase.Idle && mode == ScrollMode.Voice && !micAvailable

/**
 * Verdadeiro quando, na pausa do modo Voz, o microfone não está disponível: o motor falhou ao preparar ou a
 * captura não abriu. A tela mostra o aviso com "Tentar de novo" e "Usar só o modo Constante". Derivada de campos
 * existentes, sem alterar a `data class` (spec 0012, AC12).
 */
val PrompterUiState.voiceUnavailableInPause: Boolean
    get() = phase is ReadingPhase.Paused && mode == ScrollMode.Voice && !micAvailable
