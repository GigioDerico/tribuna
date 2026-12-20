package io.github.gigioderico.tribuna.viewmodel

import io.github.gigioderico.tribuna.data.AppSettings
import io.github.gigioderico.tribuna.data.ScrollMode
import io.github.gigioderico.tribuna.data.SettingsRepository
import io.github.gigioderico.tribuna.speech.EngineState
import io.github.gigioderico.tribuna.speech.FakeSpeechEngine
import io.github.gigioderico.tribuna.speech.SessionId
import io.github.gigioderico.tribuna.speech.SpeechEngine
import io.github.gigioderico.tribuna.speech.SpeechEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class AjustesDaPausa : SettingsRepository {
    private val valor = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = valor.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) = valor.update(transform)
}

/**
 * Motor para os estados que o `FakeSpeechEngine` não reproduz (spec 0012, AC10, AC11, AC13, AC14, AC16).
 *
 * - [resultados] diz se cada `prepare()` passa, em ordem; o último se repete.
 * - [porta], se houver, segura o `prepare()` em `Preparing` até o teste completar.
 * - Com [microfoneAbre] falso, `startCapture()` não abre e o motor fica em `Ready`, como o `VoskEngine`.
 * - O delegado começa pronto; o estado exposto é deste motor e só copia o do delegado depois de operar nele.
 */
private class MotorControlado(
    private val resultados: List<Boolean>,
) : SpeechEngine {
    private val delegate = FakeSpeechEngine().also { runBlocking { it.prepare() } }
    private val estado = MutableStateFlow(EngineState.Idle)
    var porta: CompletableDeferred<Unit>? = null
    var microfoneAbre = true
    var preparos = 0
        private set
    var capturas = 0
        private set

    override val events: Flow<SpeechEvent> = delegate.events
    override val state: StateFlow<EngineState> = estado.asStateFlow()
    val recognizers get() = delegate.recognizers

    override suspend fun prepare(): Result<Unit> {
        val passa = resultados[minOf(preparos, resultados.lastIndex)]
        preparos++
        estado.value = EngineState.Preparing
        porta?.await()
        estado.value = if (passa) EngineState.Ready else EngineState.Failed
        return if (passa) Result.success(Unit) else Result.failure(IllegalStateException("modelo ausente"))
    }

    override fun startCapture() {
        capturas++
        check(estado.value == EngineState.Ready) { "startCapture exige Ready; estado: ${estado.value}" }
        if (!microfoneAbre) return
        delegate.startCapture()
        estado.value = delegate.state.value
    }

    override fun stopCapture() {
        delegate.stopCapture()
        estado.value = delegate.state.value
    }

    override fun beginSession(vocabulary: List<String>?): SessionId =
        delegate.beginSession(vocabulary).also {
            estado.value =
                delegate.state.value
        }

    override fun endSession() {
        if (estado.value != EngineState.Recognizing) return
        delegate.endSession()
        estado.value = delegate.state.value
    }

    override fun release() = delegate.release()
}

/** Troca de modo na pausa, Encerrar e aviso do microfone na pausa (spec 0012, AC5 a AC16). */
@OptIn(ExperimentalCoroutinesApi::class)
class PrompterPausaTrocaModoTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val ajustes = AjustesDaPausa()
    private val engine = FakeSpeechEngine()
    private lateinit var viewModel: PrompterViewModel

    private val state get() = viewModel.uiState.value

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        runBlocking { engine.prepare() }
        viewModel = PrompterViewModel(engine, ajustes)
        viewModel.setText(ROTEIRO)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fechado(estado: EngineState) = estado != EngineState.Capturing && estado != EngineState.Recognizing

    private fun comMotor(motor: MotorControlado) = PrompterViewModel(motor, ajustes).also { it.setText(ROTEIRO) }

    /** Constante, Iniciar, Pausar e Voz: com o motor fora do ar, o aviso da pausa aparece (AC10). */
    private fun pausaComAviso(motor: MotorControlado): PrompterViewModel {
        val vm = comMotor(motor)
        vm.changeMode(ScrollMode.Constant)
        vm.startReading()
        vm.pauseReading()
        vm.changeMode(ScrollMode.Voice)
        assertTrue(vm.uiState.value.voiceUnavailableInPause)
        return vm
    }

    // ------------------------------------------------------------ AC5

    @Test
    fun sondaDoRevisor_constanteNaPausaEEncerrar_naoDeixaOMicrofoneAberto() {
        viewModel.startReading()
        engine.hearFinal(FALA.take(4))
        viewModel.pauseReading()
        val cursor = state.cursor

        viewModel.changeMode(ScrollMode.Constant)
        assertEquals(EngineState.Ready, engine.state.value)
        assertEquals(ReadingPhase.Paused, state.phase)
        assertEquals(cursor, state.cursor)

        viewModel.endReading()
        assertEquals(EngineState.Ready, engine.state.value)
        assertEquals(ReadingPhase.Idle, state.phase)

        viewModel.changeMode(ScrollMode.Voice)
        viewModel.startReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(EngineState.Recognizing, engine.state.value)
        val anteriores = engine.recognizers.dropLast(1).map { it.session }
        assertEquals(1, anteriores.size)
        assertFalse(engine.recognizers.last().session in anteriores)
    }

    // ------------------------------------------------------------ AC6

    private fun confere(acao: String) {
        val s = state
        val motor = engine.state.value
        if (s.mode == ScrollMode.Constant || s.phase == ReadingPhase.Idle) {
            assertTrue("$acao: motor=$motor modo=${s.mode} fase=${s.phase}", fechado(motor))
        }
    }

    @Test
    fun microfone_vozPausaConstanteRetomarPausarEncerrar() {
        viewModel.startReading()
        confere("iniciar em Voz")
        viewModel.pauseReading()
        confere("pausar")
        viewModel.changeMode(ScrollMode.Constant)
        confere("Constante")
        viewModel.resumeReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        confere("retomar")
        viewModel.pauseReading()
        confere("pausar de novo")
        viewModel.endReading()
        confere("encerrar")
    }

    @Test
    fun microfone_constantePausaVozConstanteEncerrar() {
        viewModel.changeMode(ScrollMode.Constant)
        confere("Constante no Editor")
        viewModel.startReading()
        confere("iniciar em Constante")
        viewModel.pauseReading()
        confere("pausar")
        viewModel.changeMode(ScrollMode.Voice)
        confere("Voz")
        viewModel.changeMode(ScrollMode.Constant)
        confere("Constante de novo")
        viewModel.endReading()
        confere("encerrar")
    }

    @Test
    fun microfone_vozPausaConstanteVozRetomarEncerrar() {
        viewModel.startReading()
        confere("iniciar em Voz")
        viewModel.pauseReading()
        confere("pausar")
        viewModel.changeMode(ScrollMode.Constant)
        confere("Constante")
        viewModel.changeMode(ScrollMode.Voice)
        confere("Voz")
        viewModel.resumeReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(EngineState.Recognizing, engine.state.value)
        viewModel.endReading()
        confere("encerrar")
    }

    @Test
    fun trocarDeModoNoEditor_naoTocaOMicrofone() {
        viewModel.changeMode(ScrollMode.Constant)
        assertEquals(EngineState.Ready, engine.state.value)
        viewModel.changeMode(ScrollMode.Voice)
        assertEquals(EngineState.Ready, engine.state.value)
        assertEquals(ReadingPhase.Idle, state.phase)
    }

    // ------------------------------------------------------------ AC7

    @Test
    fun constanteParaVoz_comMotorPronto_abreACapturaEASessaoSoAoRetomar() {
        viewModel.changeMode(ScrollMode.Constant)
        viewModel.startReading()
        viewModel.pauseReading()

        viewModel.changeMode(ScrollMode.Voice)
        assertEquals(EngineState.Capturing, engine.state.value)
        assertEquals(ReadingPhase.Paused, state.phase)
        assertTrue(engine.recognizers.isEmpty())

        viewModel.resumeReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(1, engine.recognizers.size)
        assertEquals(EngineState.Recognizing, engine.state.value)
    }

    // ------------------------------------------------------------ AC8

    @Test
    fun voltaParaVoz_falaDaSessaoAntigaNaoMoveOCursor() {
        viewModel.startReading()
        val sessaoA = engine.recognizers.last()
        sessaoA.final(FALA)
        val p = state.cursor
        assertEquals(P, p)

        viewModel.pauseReading()
        viewModel.changeMode(ScrollMode.Constant)
        viewModel.changeMode(ScrollMode.Voice)
        viewModel.resumeReading()
        val sessaoB = engine.recognizers.last()
        assertFalse(sessaoA.session == sessaoB.session)

        // O primeiro parcial só prepara o reconciliador; a partir do segundo ele devolveria palavras.
        sessaoA.partial(SEGUINTE.take(2))
        sessaoA.partial(SEGUINTE.take(3))
        sessaoA.partial(SEGUINTE.take(4))
        sessaoA.final(SEGUINTE)
        assertEquals(p, state.cursor)

        sessaoB.final(SEGUINTE)
        assertTrue("cursor=${state.cursor}", state.cursor > p)
    }

    // ------------------------------------------------------------ AC9

    @Test
    fun idaEVoltaNaPausa_preservaAPosicao() {
        viewModel.startReading()
        engine.hearFinal(FALA)
        val p = state.cursor
        assertTrue(p >= 10)

        viewModel.pauseReading()
        viewModel.changeMode(ScrollMode.Constant)
        assertEquals(p, state.cursor)
        viewModel.changeMode(ScrollMode.Voice)
        assertEquals(p, state.cursor)

        viewModel.resumeReading()
        engine.hearFinal(SEGUINTE)
        assertTrue("cursor=${state.cursor}", state.cursor > p)
    }

    // ------------------------------------------------------------ AC10

    @Test
    fun constanteParaVoz_comMotorFalho_naoAbreOMicrofoneEAvisa() {
        val motor = MotorControlado(listOf(false))
        val vm = comMotor(motor)
        assertEquals(EngineState.Failed, motor.state.value)
        vm.changeMode(ScrollMode.Constant)
        vm.startReading()
        vm.pauseReading()

        vm.changeMode(ScrollMode.Voice)
        assertEquals(0, motor.capturas)
        with(vm.uiState.value) {
            assertEquals(ReadingPhase.Paused, phase)
            assertEquals(ScrollMode.Voice, mode)
            assertFalse(micAvailable)
            assertTrue(voiceUnavailableInPause)
        }

        vm.resumeReading()
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.voiceUnavailableInPause)
        assertEquals(0, motor.capturas)
    }

    // ------------------------------------------------------------ AC11

    @Test
    fun constanteParaVoz_comMotorPreparando_abreSoAoRetomar() {
        val porta = CompletableDeferred<Unit>()
        val motor = MotorControlado(listOf(true)).apply { this.porta = porta }
        val vm = comMotor(motor)
        assertEquals(EngineState.Preparing, motor.state.value)
        vm.changeMode(ScrollMode.Constant)
        vm.startReading()
        vm.pauseReading()

        vm.changeMode(ScrollMode.Voice)
        assertEquals(0, motor.capturas)
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)

        porta.complete(Unit)
        assertEquals(EngineState.Ready, motor.state.value)
        vm.resumeReading()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(1, motor.recognizers.size)
        assertEquals(EngineState.Recognizing, motor.state.value)
    }

    // ------------------------------------------------------------ AC12

    @Test
    fun avisoDaPausa_soEmPausaNoModoVozSemMicrofone() {
        val base = PrompterUiState()
        val casos =
            listOf(
                Triple(ReadingPhase.Paused, ScrollMode.Voice, false) to true,
                Triple(ReadingPhase.Paused, ScrollMode.Constant, false) to false,
                Triple(ReadingPhase.Paused, ScrollMode.Voice, true) to false,
                Triple(ReadingPhase.Idle, ScrollMode.Voice, false) to false,
                Triple(ReadingPhase.Reading, ScrollMode.Voice, false) to false,
                Triple(ReadingPhase.Finished(0L), ScrollMode.Voice, false) to false,
            )
        for ((entrada, esperado) in casos) {
            val (phase, mode, mic) = entrada
            val s = base.copy(phase = phase, mode = mode, micAvailable = mic)
            assertEquals("$entrada", esperado, s.voiceUnavailableInPause)
        }
    }

    // ------------------------------------------------------------ AC13

    @Test
    fun tentarDeNovoNaPausa_motorRecuperado_abreACapturaSemSessao() {
        val motor = MotorControlado(listOf(false, true))
        val vm = pausaComAviso(motor)
        val antes = motor.preparos

        vm.retryVoiceInPause()
        assertEquals(antes + 1, motor.preparos)
        assertEquals(EngineState.Capturing, motor.state.value)
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)
        assertFalse(vm.uiState.value.voiceUnavailableInPause)
        assertTrue(motor.recognizers.isEmpty())

        vm.resumeReading()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(1, motor.recognizers.size)
    }

    @Test
    fun tentarDeNovoNaPausa_novaFalha_mantemOAviso() {
        val motor = MotorControlado(listOf(false))
        val vm = pausaComAviso(motor)
        val antes = motor.preparos

        vm.retryVoiceInPause()
        assertEquals(antes + 1, motor.preparos)
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.voiceUnavailableInPause)
        assertEquals(0, motor.capturas)
    }

    @Test
    fun tentarDeNovoNaPausa_depoisDeFalhaDeCaptura_abreOMicrofone() {
        val motor = MotorControlado(listOf(true)).apply { microfoneAbre = false }
        val vm = comMotor(motor)
        vm.startReading()
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.voiceUnavailableInPause)

        motor.microfoneAbre = true
        val antes = motor.preparos
        vm.retryVoiceInPause()
        assertEquals(antes, motor.preparos)
        assertEquals(EngineState.Capturing, motor.state.value)
        assertFalse(vm.uiState.value.voiceUnavailableInPause)
        vm.resumeReading()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(EngineState.Recognizing, motor.state.value)
    }

    // ------------------------------------------------------------ AC14

    private fun tentarDeNovoComPreparoPendente(): Triple<MotorControlado, PrompterViewModel, CompletableDeferred<Unit>> {
        val motor = MotorControlado(listOf(false, true))
        val vm = pausaComAviso(motor)
        val porta = CompletableDeferred<Unit>()
        motor.porta = porta
        vm.retryVoiceInPause()
        assertEquals(EngineState.Preparing, motor.state.value)
        return Triple(motor, vm, porta)
    }

    @Test
    fun tentarDeNovoNaPausa_encerrarDuranteOPreparo_naoAbreOMicrofone() {
        val (motor, vm, porta) = tentarDeNovoComPreparoPendente()
        vm.endReading()
        porta.complete(Unit)
        assertEquals(0, motor.capturas)
        assertEquals(EngineState.Ready, motor.state.value)
    }

    @Test
    fun tentarDeNovoNaPausa_trocarParaConstanteDuranteOPreparo_naoAbreOMicrofone() {
        val (motor, vm, porta) = tentarDeNovoComPreparoPendente()
        vm.changeMode(ScrollMode.Constant)
        porta.complete(Unit)
        assertEquals(0, motor.capturas)
        assertEquals(EngineState.Ready, motor.state.value)
    }

    @Test
    fun tentarDeNovoNaPausa_segundoPlanoDuranteOPreparo_naoAbreOMicrofone() {
        val (motor, vm, porta) = tentarDeNovoComPreparoPendente()
        vm.onActivityStop(isChangingConfigurations = false)
        porta.complete(Unit)
        assertEquals(0, motor.capturas)
        assertEquals(EngineState.Ready, motor.state.value)
    }

    @Test
    fun tentarDeNovoDuasVezes_preparaUmaVezEAbreOMicrofone() {
        val (motor, vm, porta) = tentarDeNovoComPreparoPendente()
        val preparos = motor.preparos
        vm.retryVoiceInPause()
        porta.complete(Unit)
        assertEquals(preparos, motor.preparos)
        assertEquals(1, motor.capturas)
        assertEquals(EngineState.Capturing, motor.state.value)
        assertFalse(vm.uiState.value.voiceUnavailableInPause)
    }

    // ------------------------------------------------------------ AC15

    @Test
    fun usarSoConstanteNaPausa_fechaOMicrofoneETiraOAviso() {
        val motor = MotorControlado(listOf(false))
        val vm = pausaComAviso(motor)

        vm.changeMode(ScrollMode.Constant)
        with(vm.uiState.value) {
            assertEquals(ScrollMode.Constant, mode)
            assertEquals(ReadingPhase.Paused, phase)
            assertFalse(voiceUnavailableInPause)
        }
        assertTrue(fechado(motor.state.value))
    }

    // ------------------------------------------------------------ AC16

    @Test
    fun iniciarEmVoz_motorPronto_le() {
        viewModel.startReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(EngineState.Recognizing, engine.state.value)
        assertEquals(1, engine.recognizers.size)
    }

    @Test
    fun iniciarEmVoz_motorIdle_preparaELe() {
        Dispatchers.resetMain()
        val adiado = StandardTestDispatcher()
        Dispatchers.setMain(adiado)
        val motor = FakeSpeechEngine()
        val vm = PrompterViewModel(motor, ajustes)
        vm.setText(ROTEIRO)
        assertEquals(EngineState.Idle, motor.state.value)

        vm.startReading()
        adiado.scheduler.runCurrent()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(EngineState.Recognizing, motor.state.value)
        assertEquals(1, motor.recognizers.size)
    }

    @Test
    fun iniciarEmVoz_motorFalhoQueSeRecupera_le() {
        val motor = MotorControlado(listOf(false, true))
        val vm = comMotor(motor)
        assertEquals(EngineState.Failed, motor.state.value)
        vm.startReading()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(1, motor.recognizers.size)
    }

    @Test
    fun iniciarEmVoz_motorFalhoQueNaoSeRecupera_mostraAFalhaDePreparo() {
        val motor = MotorControlado(listOf(false))
        val vm = comMotor(motor)
        vm.startReading()
        assertEquals(ReadingPhase.Idle, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.voicePrepareFailed)
        assertEquals(0, motor.capturas)
    }

    @Test
    fun iniciarEmVoz_comCapturaOrfa_fechaEReabreLimpo() {
        // Estado da sonda do AC5 antes da correção: fase Idle e microfone aberto. Nenhuma sequência do app
        // chega aqui depois da correção, por isso o teste abre a captura direto no motor.
        engine.startCapture()
        assertEquals(ReadingPhase.Idle, state.phase)

        viewModel.startReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(EngineState.Recognizing, engine.state.value)
        assertEquals(1, engine.recognizers.size)
    }

    @Test
    fun iniciarEmVoz_comSessaoOrfa_abreSessaoNovaEIgnoraAAntiga() {
        engine.startCapture()
        engine.beginSession()
        val orfa = engine.recognizers.single()

        viewModel.startReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(2, engine.recognizers.size)
        assertNotNull(engine.recognizers.last())

        orfa.final(FALA.take(4))
        assertEquals(0, state.cursor)
        engine.hearFinal(FALA.take(4))
        assertEquals(3, state.cursor)
    }

    private companion object {
        // Trecho de etapa0/textos/T05.txt, o mesmo do PrompterViewModelTest.
        const val ROTEIRO =
            "Ouvir bem é uma habilidade que quase ninguém pratica de propósito. " +
                "A maioria de nós escuta apenas o suficiente para preparar a próxima frase. " +
                "Enquanto a outra pessoa fala, já estamos organizando a resposta, procurando um exemplo melhor " +
                "ou esperando a pausa certa para entrar na conversa. " +
                "Muitas vezes, é nesse intervalo que a pessoa encontra coragem para dizer o que realmente queria dizer."

        /** A primeira frase falada: leva o cursor a [P]. */
        val FALA = listOf("ouvir", "bem", "é", "uma", "habilidade", "que", "quase", "ninguém", "pratica", "de", "propósito")

        /** As palavras logo depois de [P]. */
        val SEGUINTE = listOf("a", "maioria", "de", "nós")

        const val P = 10
    }
}
