package io.github.gigioderico.tribuna.viewmodel

import io.github.gigioderico.tribuna.align.AlignParams
import io.github.gigioderico.tribuna.data.AppSettings
import io.github.gigioderico.tribuna.data.ScrollMode
import io.github.gigioderico.tribuna.data.SettingsRepository
import io.github.gigioderico.tribuna.speech.EngineError
import io.github.gigioderico.tribuna.speech.EngineState
import io.github.gigioderico.tribuna.speech.FakeSpeechEngine
import io.github.gigioderico.tribuna.speech.SessionId
import io.github.gigioderico.tribuna.speech.SpeechEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class AjustesEmMemoria : SettingsRepository {
    private val valor = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = valor.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) = valor.update(transform)
}

/** Motor cujo `prepare` falha enquanto [falha] for verdadeiro e espera [porta], se houver. */
private class MotorComFalha(
    private val delegate: FakeSpeechEngine = FakeSpeechEngine(),
) : SpeechEngine by delegate {
    var falha = true
    var microfoneAbre = true
    var porta: CompletableDeferred<Unit>? = null
    var preparos = 0
    var capturas = 0
    private val estado = MutableStateFlow(EngineState.Idle)
    override val state = estado.asStateFlow()
    val sessoes get() = delegate.recognizers.size

    override suspend fun prepare(): Result<Unit> {
        preparos++
        estado.value = EngineState.Preparing
        porta?.await()
        if (falha) {
            estado.value = EngineState.Failed
            return Result.failure(IllegalStateException("modelo ausente"))
        }
        return delegate.prepare().also { estado.value = delegate.state.value }
    }

    override fun startCapture() {
        capturas++
        if (!microfoneAbre) return
        delegate.startCapture()
        estado.value = delegate.state.value
    }

    override fun beginSession(vocabulary: List<String>?): SessionId =
        delegate.beginSession(vocabulary).also { estado.value = delegate.state.value }
}

/** Iniciar, reiniciar, falha ao preparar e espera de 2 s no fim (spec 0010, AC9 a AC12 e AC15). */
@OptIn(ExperimentalCoroutinesApi::class)
class PrompterInicioEFimTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val engine = FakeSpeechEngine()
    private val ajustes = AjustesEmMemoria()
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

    private fun passa(ms: Long) {
        dispatcher.scheduler.advanceTimeBy(ms)
        dispatcher.scheduler.runCurrent()
    }

    private fun le(
        de: Int,
        ate: Int,
    ) = engine.hearFinal(PALAVRAS.subList(de, ate + 1))

    private fun leAteOFim() {
        viewModel.startReading()
        le(0, ULTIMO)
        assertEquals(ULTIMO, state.cursor)
    }

    // ------------------------------------------------------------ AC9 e AC10

    @Test
    fun iniciarDepoisDoFim_comecaDoInicio() {
        leAteOFim()
        passa(2_000)
        assertTrue(state.phase is ReadingPhase.Finished)
        viewModel.endReading()
        assertEquals(ReadingPhase.Idle, state.phase)
        assertEquals(ROTEIRO, state.text)

        viewModel.startReading()
        assertEquals(0, state.cursor)
        assertEquals(ReadingPhase.Reading, state.phase)
        le(0, 3)
        assertEquals(3, state.cursor)
        assertEquals(ReadingPhase.Reading, state.phase)
    }

    @Test
    fun iniciarComOCursorNoUltimoToken_semTerPassadoPorFinished_comecaDoInicio() {
        leAteOFim()
        viewModel.endReading()
        viewModel.startReading()
        assertEquals(0, state.cursor)
    }

    @Test
    fun leituraInterrompida_voltaAMesmaPalavra_mesmoComAjusteNoMeio() =
        runBlocking {
            viewModel.startReading()
            le(0, 4)
            viewModel.endReading()
            assertEquals(4, state.cursor)
            ajustes.update { it.copy(fontSizeSp = it.fontSizeSp + 2) }

            viewModel.startReading()
            assertEquals(4, state.cursor)
            assertEquals(ReadingPhase.Reading, state.phase)
            le(5, 7)
            assertEquals(7, state.cursor)
        }

    @Test
    fun leituraInterrompidaDepoisDeFalha_avancaComAProximaFala() {
        viewModel.startReading()
        le(0, 4)
        engine.hearFinal(List(4) { "[unk]" })
        viewModel.endReading()
        viewModel.startReading()
        // Similaridade 0,76: segue como palavra seguinte (limite curto 0,55), mas não bastaria para retomar (0,82).
        engine.hearFinal(listOf("habilitado", "qui"))
        assertEquals(5, state.cursor)
    }

    @Test
    fun ajusteDuranteALeitura_naoPerdeOPonto() =
        runBlocking {
            viewModel.startReading()
            le(0, 7)
            ajustes.update { it.copy(sensitivity = "Conservador") }
            // Uma palavra só: com a posição zerada, a retomada ainda não teria sequência para voltar sozinha.
            le(8, 8)
            assertEquals(8, state.cursor)
        }

    // ------------------------------------------------------------ AC11

    @Test
    fun reiniciarNoFim_abreLeituraNova() {
        leAteOFim()
        val antigo = engine.recognizers.last()
        passa(2_000)
        assertTrue(state.phase is ReadingPhase.Finished)
        assertTrue(state.elapsedMs > 0L)

        viewModel.restartReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(0, state.cursor)
        assertEquals(0L, state.elapsedMs)
        assertNotEquals(antigo.session, engine.recognizers.last().session)

        antigo.final(PALAVRAS.take(4))
        assertEquals(0, state.cursor)
        le(0, 3)
        assertEquals(3, state.cursor)
        passa(1_000)
        assertEquals(1_000L, state.elapsedMs)
    }

    @Test
    fun reiniciarNaPausa_naoZeraOCronometro() {
        viewModel.startReading()
        le(0, 4)
        passa(1_000)
        viewModel.pauseReading()
        viewModel.restartReading()
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(0, state.cursor)
        assertEquals(1_000L, state.elapsedMs)
    }

    @Test
    fun reiniciarNoFim_parciaisAtrasadosDaSessaoAntigaNaoMovemOCursor() {
        leAteOFim()
        val antigo = engine.recognizers.last()
        passa(2_000)
        assertTrue(state.phase is ReadingPhase.Finished)
        viewModel.restartReading()
        assertEquals(0, state.cursor)

        // O primeiro parcial só prepara o reconciliador; a partir do segundo ele devolve palavras.
        antigo.partial(PALAVRAS.take(2))
        antigo.partial(PALAVRAS.take(3))
        antigo.partial(PALAVRAS.take(4))
        antigo.partial(PALAVRAS.take(5))
        assertEquals(0, state.cursor)
        assertEquals(ReadingPhase.Reading, state.phase)
        le(0, 3)
        assertEquals(3, state.cursor)
    }

    @Test
    fun reiniciarNoFim_erroDaSessaoAntigaNaoPausaALeitura() {
        leAteOFim()
        val antigo = engine.recognizers.last()
        passa(2_000)
        viewModel.restartReading()
        assertEquals(ReadingPhase.Reading, state.phase)

        antigo.error(EngineError.Internal)
        assertEquals(ReadingPhase.Reading, state.phase)
        assertTrue(state.micAvailable)

        engine.recognizers.last().error(EngineError.Internal)
        assertEquals(ReadingPhase.Paused, state.phase)
    }

    // ------------------------------------------------------------ OPR-068: ajuste e modo

    @Test
    fun trocarSensibilidadeComALeituraEmCurso_valeParaAProximaFala() =
        runBlocking {
            viewModel.startReading()
            ajustes.update { it.copy(sensitivity = "Conservador") }
            // Conservador (k = 3) não anda com 2 palavras; o perfil Normal (k = 2) andaria para 1.
            le(0, 1)
            assertEquals(0, state.cursor)
            le(2, 2)
            assertEquals(2, state.cursor)
        }

    @Test
    fun fim_naoEncerraNoModoConstante() {
        viewModel.startInConstantMode()
        assertEquals(ScrollMode.Constant, state.mode)
        viewModel.reposition(ULTIMO)
        assertEquals(ULTIMO, state.cursor)
        passa(10_000)
        assertEquals(ReadingPhase.Reading, state.phase)
    }

    // ------------------------------------------------------------ AC12

    private fun comMotorQueFalha(): Pair<MotorComFalha, PrompterViewModel> {
        val motor = MotorComFalha()
        val vm = PrompterViewModel(motor, ajustes)
        vm.setText(ROTEIRO)
        vm.startReading()
        assertTrue(vm.uiState.value.voicePrepareFailed)
        assertEquals(ReadingPhase.Idle, vm.uiState.value.phase)
        assertEquals(ROTEIRO, vm.uiState.value.text)
        return motor to vm
    }

    @Test
    fun falhaAoPreparar_tentarDeNovoComMotorRecuperado_le() {
        val (motor, vm) = comMotorQueFalha()
        motor.falha = false
        vm.startReading()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertFalse(vm.uiState.value.voicePrepareFailed)
        assertEquals(1, motor.sessoes)
    }

    @Test
    fun falhaAoPreparar_tentarDeNovoComNovaFalha_mantemAMensagem() {
        val (motor, vm) = comMotorQueFalha()
        val antes = motor.preparos
        vm.startReading()
        assertEquals(antes + 1, motor.preparos)
        assertTrue(vm.uiState.value.voicePrepareFailed)
    }

    @Test
    fun falhaAoPreparar_usarConstante_leSemMicrofone() {
        val (motor, vm) = comMotorQueFalha()
        vm.startInConstantMode()
        assertEquals(ReadingPhase.Reading, vm.uiState.value.phase)
        assertEquals(ScrollMode.Constant, vm.uiState.value.mode)
        assertFalse(vm.uiState.value.voicePrepareFailed)
        assertEquals(0, motor.capturas)
        assertEquals(0, motor.sessoes)
    }

    @Test
    fun falhaDeCapturaNaoMostraFalhaDePreparo() {
        val motor = MotorComFalha().apply { falha = false }
        motor.microfoneAbre = false
        val vm = PrompterViewModel(motor, ajustes)
        vm.setText(ROTEIRO)
        vm.startReading()
        assertEquals(ReadingPhase.Paused, vm.uiState.value.phase)
        assertFalse(vm.uiState.value.micAvailable)
        assertFalse(vm.uiState.value.voicePrepareFailed)
    }

    @Test
    fun sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois() {
        val (motor, vm) = comMotorQueFalha()
        motor.falha = false
        val porta = CompletableDeferred<Unit>()
        motor.porta = porta
        vm.startReading()
        assertFalse(vm.uiState.value.voicePrepareFailed)
        vm.endReading()
        porta.complete(Unit)
        assertEquals(EngineState.Ready, motor.state.value)
        assertEquals(ReadingPhase.Idle, vm.uiState.value.phase)
        assertEquals(0, motor.capturas)
    }

    // ------------------------------------------------------------ AC15

    @Test
    fun fim_soDepoisDeDoisSegundosNoUltimoToken() {
        leAteOFim()
        passa(1_999)
        assertEquals(ReadingPhase.Reading, state.phase)
        passa(1)
        assertTrue(state.phase is ReadingPhase.Finished)
        assertEquals(EngineState.Ready, engine.state.value)
    }

    @Test
    fun fim_falaQueMantemOUltimoToken_naoReiniciaAContagem() {
        leAteOFim()
        passa(1_500)
        engine.hearFinal(listOf("[unk]"))
        assertEquals(ULTIMO, state.cursor)
        passa(499)
        assertEquals(ReadingPhase.Reading, state.phase)
        passa(1)
        assertTrue(state.phase is ReadingPhase.Finished)
    }

    @Test
    fun fim_recuoAutomaticoCancela() {
        leAteOFim()
        passa(1_500)
        le(ULTIMO - 4, ULTIMO - 2)
        assertEquals(ULTIMO - 2, state.cursor)
        passa(10_000)
        assertEquals(ReadingPhase.Reading, state.phase)
        le(ULTIMO - 1, ULTIMO)
        assertEquals(ULTIMO, state.cursor)
        passa(1_999)
        assertEquals(ReadingPhase.Reading, state.phase)
        passa(1)
        assertTrue(state.phase is ReadingPhase.Finished)
    }

    @Test
    fun fim_toqueEmOutraPalavraCancela() {
        leAteOFim()
        passa(1_500)
        viewModel.reposition(3)
        passa(10_000)
        assertEquals(ReadingPhase.Reading, state.phase)
        assertEquals(3, state.cursor)
    }

    @Test
    fun fim_pausaCancela_eRetomarContaDoZero() {
        leAteOFim()
        passa(1_500)
        viewModel.pauseReading()
        passa(10_000)
        assertEquals(ReadingPhase.Paused, state.phase)
        viewModel.resumeReading()
        passa(1_999)
        assertEquals(ReadingPhase.Reading, state.phase)
        passa(1)
        assertTrue(state.phase is ReadingPhase.Finished)
    }

    @Test
    fun fim_encerrarESegundoPlanoCancelam() {
        leAteOFim()
        passa(1_500)
        viewModel.onActivityStop(isChangingConfigurations = false)
        passa(10_000)
        assertEquals(ReadingPhase.Paused, state.phase)

        viewModel.endReading()
        passa(10_000)
        assertEquals(ReadingPhase.Idle, state.phase)
        viewModel.setText(ROTEIRO)
        leAteOFim()
        passa(1_500)
        viewModel.endReading()
        passa(10_000)
        assertEquals(ReadingPhase.Idle, state.phase)
    }

    // ------------------------------------------------------------ parâmetros

    /** Os mesmos valores de `PerfisDoApp`, em `ReproducaoVoskTest` do `:core` (OPR-063). */
    @Test
    fun parametrosDoAppSaoOsDaReproducao() {
        assertEquals(AlignParams(3, 30, 0.65, 0.88), PrompterViewModel.resolveSensitivityParams("Conservador"))
        assertEquals(AlignParams(2, 45, 0.55, 0.82), PrompterViewModel.resolveSensitivityParams("Normal"))
        assertEquals(AlignParams(2, 60, 0.50, 0.78), PrompterViewModel.resolveSensitivityParams("Ágil"))
    }

    private companion object {
        // Primeira frase de etapa0/textos/T05.txt.
        const val ROTEIRO = "Ouvir bem é uma habilidade que quase ninguém pratica de propósito."
        val PALAVRAS = ROTEIRO.removeSuffix(".").split(" ")
        val ULTIMO = PALAVRAS.lastIndex
    }
}
