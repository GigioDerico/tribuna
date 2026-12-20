package io.github.gigioderico.tribuna.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.gigioderico.tribuna.align.AlignConstants
import io.github.gigioderico.tribuna.align.AlignParams
import io.github.gigioderico.tribuna.align.AlignPresets
import io.github.gigioderico.tribuna.align.AlignState
import io.github.gigioderico.tribuna.align.Aligner
import io.github.gigioderico.tribuna.align.Move
import io.github.gigioderico.tribuna.align.PartialReconciler
import io.github.gigioderico.tribuna.align.Tokenizer
import io.github.gigioderico.tribuna.data.AppSettings
import io.github.gigioderico.tribuna.data.ScrollMode
import io.github.gigioderico.tribuna.data.SettingsRepository
import io.github.gigioderico.tribuna.speech.EngineState
import io.github.gigioderico.tribuna.speech.SessionId
import io.github.gigioderico.tribuna.speech.SpeechEngine
import io.github.gigioderico.tribuna.speech.SpeechEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class PrompterViewModel(
    private val speechEngine: SpeechEngine,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PrompterUiState())
    val uiState: StateFlow<PrompterUiState> = _uiState.asStateFlow()

    private var activeSessionId: SessionId? = null
    private var aligner: Aligner? = null
    private var alignState = AlignState(0, 0, 0, Move.Stay, 0.0)
    private var reconciler = PartialReconciler()
    private val tail = ArrayDeque<String>()
    private var timerJob: Job? = null
    private var appSettings = AppSettings()
    private var startRequest = 0
    private var micRetryRequest = 0
    private var finishJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                appSettings = settings
                rebuildAligner()
                _uiState.update { current ->
                    current.copy(
                        targetMs = if (settings.targetTimeMinutes > 0) settings.targetTimeMinutes * 60 * 1000L else null,
                    )
                }
            }
        }

        viewModelScope.launch {
            speechEngine.events.collect { event ->
                handleSpeechEvent(event)
            }
        }

        viewModelScope.launch {
            speechEngine.state.collect { state ->
                _uiState.update { it.copy(micAvailable = state != EngineState.Failed) }
            }
        }

        viewModelScope.launch {
            speechEngine.prepare()
        }
    }

    fun setText(newText: String) {
        val tokens = Tokenizer.tokenize(newText)
        _uiState.update {
            it.copy(
                text = newText,
                tokens = tokens,
                cursor = 0,
            )
        }
        rebuildAligner()
        alignState = AlignState(0, 0, 0, Move.Stay, 0.0)
        reconciler.reset()
        tail.clear()
    }

    /** Recria o `Aligner` com os ajustes atuais, sem tocar a posição guardada em [alignState]. */
    private fun rebuildAligner() {
        val tokens = _uiState.value.tokens
        val params = resolveSensitivityParams(appSettings.sensitivity)
        aligner = Aligner(tokens, params)
    }

    /** Inicia a leitura na posição guardada; no último token, recomeça do início (spec 0010, AC9, AC10). */
    fun startReading() {
        val state = _uiState.value
        startFrom(if (state.cursor >= state.tokens.lastIndex) 0 else state.cursor)
    }

    /** Reinicia do início: em `Finished` abre leitura nova; nas outras fases, reposiciona e retoma. */
    fun restartReading() {
        if (_uiState.value.phase is ReadingPhase.Finished) {
            startFrom(0)
        } else {
            reposition(0)
            resumeReading()
        }
    }

    /** Muda para o modo Constante e inicia, sem depender do motor de voz (spec 0010, AC12). */
    fun startInConstantMode() {
        changeMode(ScrollMode.Constant)
        startReading()
    }

    private fun startFrom(tokenIndex: Int) {
        val request = ++startRequest
        closeOrphanCapture()
        if (_uiState.value.mode == ScrollMode.Constant || speechEngine.state.value == EngineState.Ready) {
            dispatch(ReadingEvent.Start(tokenIndex))
        } else {
            // Não cancele: cancelar no meio de VoskEngine.prepare() deixa o motor em Preparing.
            viewModelScope.launch {
                val currentState = speechEngine.state.value
                if (currentState == EngineState.Idle || currentState == EngineState.Failed) {
                    speechEngine.prepare()
                }
                if (speechEngine.state.value == EngineState.Preparing) {
                    speechEngine.state.first { it != EngineState.Preparing }
                }
                if (request == startRequest && speechEngine.state.value == EngineState.Ready) {
                    dispatch(ReadingEvent.Start(tokenIndex))
                }
            }
        }
    }

    fun pauseReading() {
        dispatch(ReadingEvent.Pause)
    }

    fun resumeReading() {
        dispatch(ReadingEvent.Resume)
    }

    fun reposition(tokenIndex: Int) {
        dispatch(ReadingEvent.Reposition(tokenIndex))
    }

    fun finishReading() {
        dispatch(ReadingEvent.Finish)
    }

    fun endReading() {
        startRequest++
        micRetryRequest++
        dispatch(ReadingEvent.End)
    }

    fun changeMode(newMode: ScrollMode) {
        micRetryRequest++
        dispatch(ReadingEvent.ModeChanged(newMode, _uiState.value.cursor))
    }

    /**
     * "Tentar de novo" do aviso da pausa (spec 0012, AC13 e AC14; TRD §Troca de modo na pausa). Prepara o motor se
     * preciso e abre só a captura: a sessão abre ao retomar. Encerrar, trocar de modo ou ir ao segundo plano durante
     * o preparo desiste, e o microfone não abre depois.
     */
    fun retryVoiceInPause() {
        val state = _uiState.value
        if (state.phase != ReadingPhase.Paused || state.mode != ScrollMode.Voice) return
        val request = ++micRetryRequest
        // Não cancele: cancelar no meio de VoskEngine.prepare() deixa o motor em Preparing.
        viewModelScope.launch {
            val engineState = speechEngine.state.value
            if (engineState == EngineState.Idle || engineState == EngineState.Failed) {
                speechEngine.prepare()
            }
            if (speechEngine.state.value == EngineState.Preparing) {
                speechEngine.state.first { it != EngineState.Preparing }
            }
            val now = _uiState.value
            if (request == micRetryRequest && now.phase == ReadingPhase.Paused && now.mode == ScrollMode.Voice) {
                executeSideEffects(listOf(SideEffect.StartCapture))
            }
        }
    }

    /**
     * Fecha um microfone que ficou aberto fora da leitura (spec 0012, AC16). Em Idle ou Finished nada deveria estar
     * aberto; se estiver, Iniciar fecha e segue pelo caminho normal a partir de `Ready`, com sessão nova.
     */
    private fun closeOrphanCapture() {
        val phase = _uiState.value.phase
        if (phase !is ReadingPhase.Idle && phase !is ReadingPhase.Finished) return
        if (speechEngine.state.value == EngineState.Recognizing) {
            speechEngine.endSession()
            activeSessionId = null
        }
        if (speechEngine.state.value == EngineState.Capturing) {
            speechEngine.stopCapture()
        }
    }

    fun onActivityStop(isChangingConfigurations: Boolean) {
        if (!isChangingConfigurations) {
            micRetryRequest++
            dispatch(ReadingEvent.BackgroundChanged(isBackground = true))
        }
    }

    fun onActivityStart() {
        dispatch(ReadingEvent.BackgroundChanged(isBackground = false))
    }

    private fun dispatch(event: ReadingEvent) {
        val current = _uiState.value
        val result = ReadingStateMachine.transition(current.phase, current.mode, event)

        val reopening = event is ReadingEvent.Start && current.phase is ReadingPhase.Finished
        _uiState.update {
            it.copy(
                phase = result.newPhase,
                mode = result.newMode,
                elapsedMs = if (reopening) 0L else it.elapsedMs,
                warning = if (reopening) TimeWarning.None else it.warning,
            )
        }

        executeSideEffects(result.sideEffects)
        manageTimer(result.newPhase)
        manageFinish()
    }

    private fun executeSideEffects(effects: List<SideEffect>) {
        for (effect in effects) {
            when (effect) {
                is SideEffect.StartCapture -> {
                    // Só abre com o motor pronto: fora de Ready, startCapture lança (spec 0012, D3). Em Failed,
                    // micAvailable já é falso pelo coletor de estado; em Preparing, a sessão abre ao retomar.
                    if (speechEngine.state.value == EngineState.Ready) {
                        speechEngine.startCapture()
                        _uiState.update { it.copy(micAvailable = speechEngine.state.value == EngineState.Capturing) }
                    }
                    if (speechEngine.state.value != EngineState.Capturing) {
                        _uiState.update { it.copy(phase = ReadingPhase.Paused) }
                        return
                    }
                }

                is SideEffect.StopCapture -> {
                    val state = speechEngine.state.value
                    if (state == EngineState.Capturing || state == EngineState.Recognizing) {
                        speechEngine.stopCapture()
                    }
                }

                is SideEffect.BeginSession -> {
                    if (speechEngine.state.value == EngineState.Ready) {
                        speechEngine.startCapture()
                    }
                    if (speechEngine.state.value != EngineState.Capturing) {
                        _uiState.update { it.copy(micAvailable = false, phase = ReadingPhase.Paused) }
                        return
                    }
                    _uiState.update { it.copy(micAvailable = true) }
                    // Configuração oficial calibrada na Etapa 0 (D10): vocabulary=off (null)
                    // Vocabulário restrito com gramática Kaldi prejudica fala contínua natural
                    val sessionId = speechEngine.beginSession(vocabulary = null)
                    activeSessionId = sessionId
                    reconciler.reset()
                    tail.clear()
                }

                is SideEffect.EndSession -> {
                    speechEngine.endSession()
                    activeSessionId = null
                    reconciler.reset()
                    tail.clear()
                }

                is SideEffect.ResetPosition -> {
                    aligner?.let {
                        alignState = it.reposition(effect.tokenIndex)
                        reconciler.reset()
                        tail.clear()
                        _uiState.update { s -> s.copy(cursor = alignState.cursor) }
                    }
                }
            }
        }
    }

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            is SpeechEvent.Level -> {
                _uiState.update { it.copy(micLevel = event.rms) }
            }

            is SpeechEvent.Partial -> {
                if (event.session != activeSessionId) return
                if (_uiState.value.phase != ReadingPhase.Reading) return
                val words = reconciler.onPartial(event.words)
                if (words.isNotEmpty()) {
                    advanceCursor(words)
                }
            }

            is SpeechEvent.Final -> {
                if (event.session != activeSessionId) return
                if (_uiState.value.phase != ReadingPhase.Reading) return
                val words = reconciler.onFinal(event.words)
                if (words.isNotEmpty()) {
                    advanceCursor(words)
                }
            }

            is SpeechEvent.Error -> {
                if (event.session == null || event.session == activeSessionId) {
                    if (event.session == null) {
                        _uiState.update { it.copy(micAvailable = false) }
                    }
                    dispatch(ReadingEvent.Pause)
                }
            }
        }
    }

    private fun advanceCursor(fresh: List<String>) {
        val currentAligner = aligner ?: return
        val params = resolveSensitivityParams(appSettings.sensitivity)
        val keep = maxOf(params.k, AlignConstants.RECOVERY_WORDS)
        // Um Final pode confirmar várias palavras de uma vez. Alinhar em ordem preserva o
        // acompanhamento dentro da janela curta sem publicar posições intermediárias na tela.
        for (word in fresh) {
            tail.addLast(word)
            while (tail.size > keep) tail.removeFirst()
            alignState = currentAligner.advance(alignState, tail.toList())
        }
        _uiState.update { it.copy(cursor = alignState.cursor) }
        manageFinish()
    }

    /**
     * No modo Voz, só encerra depois de [FINISH_DELAY_MS] com o cursor no último token. Uma fala
     * nova não reinicia a contagem; qualquer saída da condição a cancela (spec 0010, AC15).
     */
    private fun manageFinish() {
        val state = _uiState.value
        val atEnd =
            state.phase is ReadingPhase.Reading &&
                state.mode == ScrollMode.Voice &&
                state.tokens.isNotEmpty() &&
                state.cursor >= state.tokens.lastIndex
        if (!atEnd) {
            finishJob?.cancel()
            finishJob = null
        } else if (finishJob == null) {
            finishJob =
                viewModelScope.launch {
                    delay(FINISH_DELAY_MS)
                    finishJob = null
                    finishReading()
                }
        }
    }

    private fun manageTimer(phase: ReadingPhase) {
        if (phase is ReadingPhase.Reading) {
            if (timerJob == null || timerJob?.isActive != true) {
                timerJob =
                    viewModelScope.launch {
                        while (true) {
                            delay(100L)
                            _uiState.update { current ->
                                val newElapsed = current.elapsedMs + 100L
                                val target = current.targetMs
                                val warning =
                                    if (target != null && target > 0) {
                                        val remaining = target - newElapsed
                                        when {
                                            remaining <= 60_000L -> TimeWarning.OneMin
                                            remaining <= 300_000L -> TimeWarning.FiveMin
                                            else -> TimeWarning.None
                                        }
                                    } else {
                                        TimeWarning.None
                                    }
                                current.copy(
                                    elapsedMs = newElapsed,
                                    warning = warning,
                                )
                            }
                        }
                    }
            }
        } else if (phase !is ReadingPhase.Paused) {
            timerJob?.cancel()
            timerJob = null
            if (phase is ReadingPhase.Idle) {
                _uiState.update { it.copy(elapsedMs = 0L, warning = TimeWarning.None) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechEngine.release()
    }

    companion object {
        private const val FINISH_DELAY_MS = 2_000L

        /**
         * Parâmetros calibrados para fala natural contínua no celular Android.
         * Reduz a latência inicial para 2 palavras no modo Normal e tolera pequenas variações fonéticas.
         */
        fun resolveSensitivityParams(sensitivity: String): AlignParams =
            when (sensitivity.lowercase(Locale.ROOT)) {
                "ágil", "agil" -> AlignParams(k = 2, window = 60, shortThreshold = 0.50, longThreshold = 0.78)
                "conservador" -> AlignParams(k = 3, window = 30, shortThreshold = 0.65, longThreshold = 0.88)
                else -> AlignParams(k = 2, window = 45, shortThreshold = 0.55, longThreshold = 0.82)
            }
    }
}
