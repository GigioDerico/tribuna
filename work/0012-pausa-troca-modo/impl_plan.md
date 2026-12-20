# Plano — 0012-pausa-troca-modo

**Autor:** arquiteto · **Spec:** `spec.md` (2026-12-19) · **Aprovação:** automática, pendente de conferência

## Resumo

A `ReadingStateMachine` passa a emitir os efeitos de captura do TRD na troca de modo na pausa e no Encerrar. O `PrompterViewModel` guarda o `startCapture` com o motor em `Ready`. Ele também fecha uma captura órfã ao Iniciar e ganha `retryVoiceInPause()`. A tela mostra o aviso do microfone dentro do `PauseOverlay`, a partir de uma extensão derivada de `PrompterUiState`. Um só agente, `interface`, na árvore principal. Depois vêm `revisor` (REVIEW) e `qa-publicacao` (QA), cada um em contexto próprio.

**Restrições globais:**

- Nenhuma assinatura de contrato do TRD muda.
- Nenhuma dependência, permissão ou chave do DataStore nova.
- Nenhum teste existente editado ou desativado.
- Strings novas em pt-BR, em `strings.xml`.
- Não edite PRD, TRD, `:core` nem `FakeSpeechEngine`.

## Contratos: nenhum muda (evidência)

- `grep -n 'ReadingEvent\|SideEffect\|TransitionResult' docs/TRD.md` não acha nada (rc = 1, rodado em 2026-12-19 sobre `1a09e66`). Os três tipos não aparecem no TRD. O TRD §Máquina de estados só fixa os efeitos de voz por nome (beginSession, endSession, startCapture, stopCapture, reposition), e esta tarefa não acrescenta nenhum efeito. A 0010 já registrou isso (`work/0010-retomada-continua/code_review.md`, linha 24).
- `ReadingEvent.ModeChanged` ganha o parâmetro `cursor: Int`, do mesmo jeito que `Start(tokenIndex)` na 0010. Esse tipo é interno do pacote `viewmodel`.
- `PrompterUiState` e `ReadingPhase` não mudam. Entra só a extensão `PrompterUiState.voiceUnavailableInPause`, ao lado de `voicePrepareFailed`.
- `SpeechEngine`, `SpeechEvent`, `SessionId`, `EngineState`, `Token`, `Aligner` e `AlignState` não mudam.
- O manifesto não muda. A prova abaixo roda `verifyMergedManifest`.

**Conclusão:** não há CIA nem portão humano.

## Arquivos que mudam

Todos em `app/src/main/kotlin/io/github/gigioderico/tribuna/` (abreviado `…/`), salvo indicação.

| Arquivo | Mudança | Requisito / seção do TRD | Agente |
|---|---|---|---|
| `…/viewmodel/ReadingStateMachine.kt` | `ModeChanged(newMode, cursor)`. Regras novas de `ModeChanged`. `End` passa a emitir `EndSession, StopCapture` nos dois modos | §Máquina de estados: Troca de modo na pausa, Encerrar, Modo Constante (AC1–AC4) | interface |
| `…/viewmodel/PrompterViewModel.kt` | Guarda de `Ready` no executor de `StartCapture`. `closeOrphanCapture()` no `startFrom`. `retryVoiceInPause()` e o contador `micRetryRequest`. `changeMode` passa o cursor | §Máquina de estados (Sessão ativa, Falha ao preparar); §Contratos, regras do SpeechEngine (AC5–AC16) | interface |
| `…/viewmodel/PrompterUiState.kt` | Só a extensão `voiceUnavailableInPause`; a `data class` não muda | Linha "Erro do motor" da tabela; spec D5 (AC12) | interface |
| `…/ui/prompter/PauseOverlay.kt` | Parâmetros `voiceUnavailable`, `onRetryVoice` e `onUseConstantMode`; aviso e duas ações | PRD §Estados adicionais (AC17) | interface |
| `…/ui/prompter/PrompterScreen.kt` | Parâmetros `onRetryVoiceInPause` e `onUseConstantModeInPause`; passa a flag ao `PauseOverlay` | AC17 | interface |
| `…/ui/navigation/TribunaApp.kt` | Liga os dois callbacks novos | AC15, AC17 | interface |
| `app/src/main/res/values/strings.xml` | `pause_voice_unavailable` | AC17 | interface |
| `app/src/test/…/viewmodel/ReadingStateMachineTest.kt` | 6 testes novos, um helper `troca(...)` e o import de `assertFalse`. Nenhum teste existente muda | AC1–AC4, AC19 | interface |
| `app/src/test/…/viewmodel/PrompterPausaTrocaModoTest.kt` (novo) | 25 testes, com `MotorControlado` e `AjustesDaPausa` privados ao arquivo | AC5–AC16, AC19 | interface |

**Testes existentes alterados para passar (AC18): nenhum.** A suíte atual (54 testes no `:app`) passa sem edição contra a implementação provada.

## Ordem e paralelismo

Um agente só (`interface`) e uma árvore só (a principal). Não há trabalho de `motor-voz`. A 0011 está aberta em paralelo. Se ela rodar Gradle ao mesmo tempo, o orquestrador cria uma worktree para esta tarefa (`git worktree add --detach .tools/worktrees/0012-interface HEAD`). Dois Gradle na mesma árvore quebram o build um do outro.

A worktree antiga `.tools/worktrees/0010-interface` ainda existe e não é usada aqui.

**Ambiente, em cada shell (Git Bash).** Não leia `local.properties`.

```bash
P=C:/Users/giorg/Projetos/Tribuna
export JAVA_HOME="$P/.tools/jdk/jdk-21.0.6+7" ANDROID_HOME="$P/.tools/android-sdk" GRADLE_USER_HOME="$P/.tools/gradle_home"
cd "$P"
```

Ordem das tarefas: 1 (testes, vermelho de compilação) → 2 (assinaturas, vermelho de comportamento) → 3 (máquina de estados) → 4 (ViewModel) → 5 (tela) → 6 (verificação).

### Tarefa 1. Testes, no vermelho de compilação

- [ ] Aplique o patch dos testes:

```bash
git apply work/0012-pausa-troca-modo/evidencias/prova-do-plano/testes-app.patch
./gradlew.bat --offline :app:testDebugUnitTest
```

- [ ] Confira: `BUILD FAILED`, com 21 erros de compilação, todos por `voiceUnavailableInPause`, `retryVoiceInPause` ou pelo parâmetro `cursor`. A saída esperada está em `evidencias/prova-do-plano/vermelho-compilacao.txt`.

### Tarefa 2. Assinaturas, no vermelho de comportamento

Esta tarefa existe só para ver o vermelho de comportamento antes da lógica.

- [ ] Em `ReadingStateMachine.kt`, acrescente `val cursor: Int` como segundo parâmetro de `data class ModeChanged`, sem valor padrão. Assim o compilador obriga cada chamada a passar o índice.
- [ ] Em `PrompterViewModel.changeMode`, troque a chamada por `dispatch(ReadingEvent.ModeChanged(newMode, _uiState.value.cursor))`.
- [ ] Acrescente um `fun retryVoiceInPause() {}` vazio.
- [ ] Em `PrompterUiState.kt`, acrescente a extensão (a mesma da Tarefa 4):

```kotlin
val PrompterUiState.voiceUnavailableInPause: Boolean
    get() = phase is ReadingPhase.Paused && mode == ScrollMode.Voice && !micAvailable
```

- [ ] Rode `./gradlew.bat --offline :app:testDebugUnitTest`. O esperado é `85 tests completed, 16 failed`, com exatamente os testes de `evidencias/prova-do-plano/vermelho-comportamento.txt`. Entre eles está `sondaDoRevisor_constanteNaPausaEEncerrar_naoDeixaOMicrofoneAberto` (AC5 vermelho, como o spec pede).

### Tarefa 3. Máquina de estados

- [ ] KDoc em `ModeChanged`: `/** [cursor] é a posição atual: a volta para Voz na pausa reposiciona nela (TRD §Troca de modo na pausa). */`
- [ ] Troque os ramos `End` e `ModeChanged` de `transition` por:

```kotlin
            is ReadingEvent.End -> {
                // TRD §Encerrar: endSession; stopCapture nos dois modos. O ViewModel ignora o que não estiver aberto.
                TransitionResult(ReadingPhase.Idle, currentMode, listOf(SideEffect.EndSession, SideEffect.StopCapture))
            }

            is ReadingEvent.ModeChanged -> {
                when {
                    event.newMode == currentMode -> {
                        TransitionResult(currentPhase, currentMode, emptyList())
                    }

                    currentPhase is ReadingPhase.Idle -> {
                        // No Editor só o modo muda: o microfone abre ao iniciar.
                        TransitionResult(currentPhase, event.newMode, emptyList())
                    }

                    currentPhase is ReadingPhase.Paused -> {
                        // TRD §Troca de modo na pausa. A posição vem antes do microfone: se a captura falhar,
                        // o executor interrompe a lista e o reposition já aconteceu.
                        val effects =
                            if (event.newMode == ScrollMode.Constant) {
                                listOf(SideEffect.StopCapture)
                            } else {
                                listOf(SideEffect.ResetPosition(event.cursor), SideEffect.StartCapture)
                            }
                        TransitionResult(ReadingPhase.Paused, event.newMode, effects)
                    }

                    else -> {
                        TransitionResult(currentPhase, currentMode, emptyList())
                    }
                }
            }
```

- [ ] `EndSession` vem antes de `StopCapture`. O `FakeSpeechEngine` exige essa ordem (`stopCapture` com sessão ativa lança). A quebra X6 prova que a ordem é coberta.
- [ ] `Finish`, `Pause`, `Resume`, `Reposition` e `BackgroundChanged` não mudam. A volta do segundo plano é o OPR-071, e a troca de modo em Reading fica fora (D11).
- [ ] Rode `./gradlew.bat --offline :app:testDebugUnitTest --tests '*ReadingStateMachineTest'`. Tudo verde.

### Tarefa 4. `PrompterViewModel`

- [ ] Executor de `SideEffect.StartCapture`, no lugar do bloco atual:

```kotlin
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
```

  O `BeginSession` não muda. Ele já abre a captura com o motor em `Ready` e segue com o motor em `Capturing`. Por isso Retomar depois de Constante → Voz (AC7, AC11) funciona sem mexer nele.

- [ ] **Defesa do AC16 (D9), no `startFrom`.** Primeira linha depois de `val request = ++startRequest`: `closeOrphanCapture()`. A função:

```kotlin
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
```

  A guarda de fase impede que um `startReading` chamado em Reading derrube a sessão viva. Ela vale para os dois modos, porque Iniciar em Constante com o microfone órfão aberto também quebraria o AC6.

- [ ] **"Tentar de novo" na pausa (D7, D8).** `private var micRetryRequest = 0`, incrementado em `endReading()`, em `changeMode()` (antes do `dispatch`) e em `onActivityStop` dentro do `if (!isChangingConfigurations)`. Depois, a função:

```kotlin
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
```

  **Decisão: contador próprio, não `startRequest`.** `onActivityStop` precisa invalidar o pedido, porque a ida ao segundo plano em Paused não muda nem fase nem modo. Se ele incrementasse `startRequest`, cancelaria também um Iniciar pendente em Idle. Isso é parte do OPR-027, que fica fora desta tarefa.

- [ ] Rode `./gradlew.bat --offline :app:testDebugUnitTest`. Esperado: `BUILD SUCCESSFUL` com 85 testes e zero falhas.

### Tarefa 5. Tela

- [ ] `PrompterUiState.kt`: ponha este KDoc sobre a extensão da Tarefa 2:

```kotlin
/**
 * Verdadeiro quando, na pausa do modo Voz, o microfone não está disponível: o motor falhou ao preparar ou a
 * captura não abriu. A tela mostra o aviso com "Tentar de novo" e "Usar só o modo Constante". Derivada de campos
 * existentes, sem alterar a `data class` (spec 0012, AC12).
 */
```

- [ ] `strings.xml`: `<string name="pause_voice_unavailable">O reconhecimento de voz não está disponível agora.</string>`. Os botões reaproveitam `voice_prepare_retry` ("Tentar de novo") e `voice_prepare_use_constant` ("Usar só o modo Constante"). A mensagem é genérica e não diz a causa.
- [ ] `PauseOverlay`: novos parâmetros `voiceUnavailable: Boolean` (depois de `theme`), `onRetryVoice: () -> Unit` e `onUseConstantMode: () -> Unit` (depois de `onToggleMode`). Todos são obrigatórios; o único chamador é o `PrompterScreen`. Acrescente ao KDoc: "Com [voiceUnavailable] (modo Voz sem microfone), mostra o aviso e troca "Continuar" e a troca de modo por "Tentar de novo" e "Usar só o modo Constante" (spec 0012, AC17). O aviso não diz a causa."
  - Com `voiceUnavailable`, no lugar dos botões "Continuar Leitura" e "Mudar para Modo …", mostre, nesta ordem:
    1. `Spacer(12.dp)`.
    2. `Text(stringResource(R.string.pause_voice_unavailable))`, com `theme.textColor`, 15 sp, `FontWeight.Medium` e `TextAlign.Center`.
    3. `Spacer(20.dp)`.
    4. `Button` "Tentar de novo" chamando `onRetryVoice`, com as cores do botão principal atual.
    5. `Spacer(10.dp)`.
    6. `OutlinedButton` "Usar só o modo Constante" chamando `onUseConstantMode`.
  - Os dois botões novos usam `Modifier.fillMaxWidth().heightIn(min = 48.dp)`, sem altura fixa e sem `maxLines`. Assim a fonte grande do sistema não corta o texto.
  - Sem `voiceUnavailable`, os dois botões atuais ficam como estão. "Reiniciar do Início" e "Concluir e Voltar ao Editor" aparecem nos dois casos.
  - **Não sobreponha o `VoicePrepareFailedOverlay` ao `PauseOverlay`.** O fundo não consome toque, então os botões de baixo continuariam clicáveis. Além disso, o orador perderia Encerrar.
- [ ] `PrompterScreen`: novos parâmetros `onRetryVoiceInPause: () -> Unit` e `onUseConstantModeInPause: () -> Unit`, depois de `onUseConstantMode`. No `PauseOverlay`, passe `voiceUnavailable = uiState.voiceUnavailableInPause`, `onRetryVoice = onRetryVoiceInPause` e `onUseConstantMode = onUseConstantModeInPause`. Importe `io.github.gigioderico.tribuna.viewmodel.voiceUnavailableInPause`.
- [ ] `TribunaApp`: `onRetryVoiceInPause = { viewModel.retryVoiceInPause() }` e `onUseConstantModeInPause = { viewModel.changeMode(ScrollMode.Constant) }`. **Não use `startInConstantMode()` aqui.** Em Paused ela chamaria `startReading()` e mexeria em `startRequest`.
- [ ] `./gradlew.bat --offline :app:ktlintFormat`, depois a Verificação.

## Testes primeiro

Os testes estão em `evidencias/prova-do-plano/testes-app.patch` e devem falhar antes do código (Tarefas 1 e 2).

`ReadingStateMachineTest` (novos):

- [ ] `modeChanged_voiceToConstantInPaused_stopsCaptureWithoutOpeningAnything` (AC1)
- [ ] `modeChanged_constantToVoiceInPaused_repositionsBeforeOpeningTheMicrophone` (AC2: lista exata `[ResetPosition(12), StartCapture]`)
- [ ] `modeChanged_toTheCurrentMode_hasNoEffect` (AC3)
- [ ] `modeChanged_inIdle_changesTheModeWithoutTouchingTheMicrophone`, `modeChanged_inFinished_isIgnored` (AC3b)
- [ ] `end_closesSessionAndCaptureInBothModes` (AC4: Reading, Paused e Finished × Voz e Constante; lista exata `[EndSession, StopCapture]`)

`PrompterPausaTrocaModoTest` (novo; roteiro: trecho de `etapa0/textos/T05.txt`, o mesmo do `PrompterViewModelTest`):

| AC | Testes |
|---|---|
| AC3b (ViewModel) | `trocarDeModoNoEditor_naoTocaOMicrofone` |
| AC5 | `sondaDoRevisor_constanteNaPausaEEncerrar_naoDeixaOMicrofoneAberto` |
| AC6 | `microfone_vozPausaConstanteRetomarPausarEncerrar`, `microfone_constantePausaVozConstanteEncerrar`, `microfone_vozPausaConstanteVozRetomarEncerrar` |
| AC7 | `constanteParaVoz_comMotorPronto_abreACapturaEASessaoSoAoRetomar` |
| AC8 | `voltaParaVoz_falaDaSessaoAntigaNaoMoveOCursor` (cursor em 10 antes da sessão B, para a retomada até W não mascarar a quebra) |
| AC9 | `idaEVoltaNaPausa_preservaAPosicao` (P = 10) |
| AC10 | `constanteParaVoz_comMotorFalho_naoAbreOMicrofoneEAvisa` |
| AC11 | `constanteParaVoz_comMotorPreparando_abreSoAoRetomar` |
| AC12 | `avisoDaPausa_soEmPausaNoModoVozSemMicrofone` (tabela de 6 casos) |
| AC13 | `tentarDeNovoNaPausa_motorRecuperado_abreACapturaSemSessao`, `tentarDeNovoNaPausa_novaFalha_mantemOAviso`, `tentarDeNovoNaPausa_depoisDeFalhaDeCaptura_abreOMicrofone`, `tentarDeNovoDuasVezes_preparaUmaVezEAbreOMicrofone` |
| AC14 | `tentarDeNovoNaPausa_encerrarDuranteOPreparo_…`, `…_trocarParaConstanteDuranteOPreparo_…`, `…_segundoPlanoDuranteOPreparo_naoAbreOMicrofone` |
| AC15 | `usarSoConstanteNaPausa_fechaOMicrofoneETiraOAviso` |
| AC16 | `iniciarEmVoz_motorPronto_le` (a), `iniciarEmVoz_motorIdle_preparaELe` (a), `iniciarEmVoz_motorFalhoQueSeRecupera_le` (a), `iniciarEmVoz_motorFalhoQueNaoSeRecupera_mostraAFalhaDePreparo` (b), `iniciarEmVoz_comCapturaOrfa_fechaEReabreLimpo` (a), `iniciarEmVoz_comSessaoOrfa_abreSessaoNovaEIgnoraAAntiga` (a). O caso (c) é `tentarDeNovoNaPausa_depoisDeFalhaDeCaptura_abreOMicrofone`, que começa em Iniciar com a captura falhando |

Notas para quem lê os testes:

- **Captura órfã (AC16).** Depois da correção, nenhuma sequência do app reproduz o estado da sonda (Idle com o microfone aberto). O teste monta esse estado chamando `engine.startCapture()`, e para a sessão órfã também `engine.beginSession()`, direto no fake.
- **Motor em `Idle` ao Iniciar.** Com `UnconfinedTestDispatcher`, o `prepare()` do `init` já roda na construção. O teste troca o Main por um `StandardTestDispatcher`, inicia e chama `runCurrent()`.
- **`MotorControlado`.** O `MotorComFalha` do `PrompterInicioEFimTest` é `private` e não atualiza o estado em `stopCapture`/`endSession`. Por isso o arquivo novo tem o próprio motor. Ele tem: roteiro de `prepare()` (lista de passa ou falha), porta `CompletableDeferred`, `microfoneAbre`, contadores `preparos` e `capturas`, e um `startCapture` que lança fora de `Ready`, como o fake e o `VoskEngine`.
- Os nomes das classes privadas (`AjustesDaPausa`, `MotorControlado`) são diferentes dos de outros arquivos do pacote. Classes privadas de topo com o mesmo nome no mesmo pacote dão nome de classe JVM duplicado.

## Privacidade (primeira camada)

- **Texto:** continua só no `PrompterViewModel`. `ModeChanged.cursor` é um `Int`. O `PauseOverlay` recebe só um `Boolean` e callbacks, então não tem como mostrar texto, exceção ou caminho. Nenhum `SavedStateHandle`, `rememberSaveable`, DataStore ou `Log` novo.
- **Áudio:** a tarefa **fecha** caminhos de microfone aberto. São eles: Voz → Constante na pausa, Encerrar no modo Constante e a captura órfã ao Iniciar.
- **Caminho novo de abertura:** `retryVoiceInPause()`. Ele abre só a captura (o áudio é lido e descartado sem reconhecedor, TRD §Microfone na pausa), só em Paused no modo Voz e só por toque do orador. Ele desiste se o orador encerrar, trocar de modo ou for ao segundo plano durante o preparo. Constante → Voz abre a captura na pausa, como o TRD manda. Nenhum áudio é gravado.
- **Dependências e permissões novas:** nenhuma. O `verifyMergedManifest` da prova continua só com `RECORD_AUDIO` (debug e release).
- **Q6:** nenhuma saída nova para texto ou áudio. As mensagens dos testes imprimem estado do motor, fase e índices.

## Verificação

Na árvore principal, depois da Tarefa 5:

```bash
./gradlew.bat --offline testDebugUnitTest lint ktlintCheck verifyMergedManifest
git diff --stat
```

Sucesso significa:

- `BUILD SUCCESSFUL`, com 85 testes no `:app` e 134 no `:core`, e zero falhas. Contar em `app/build/test-results/testDebugUnitTest/*.xml`.
- `verifyDebugMergedManifest` e `verifyReleaseMergedManifest` imprimem só `android.permission.RECORD_AUDIO`.
- O `lint` não traz aviso novo. Na prova ficaram só os dois avisos antigos (`DataExtractionRules` e `ObsoleteSdkInt`).
- O diff só tem os 9 arquivos da tabela, mais `work/0012-*`, o registro e a memória dos agentes.

**AC17 (QA, no aparelho):** não há `androidTest` nem dependência de ui-test no app. Acrescentar `ui-test-manifest` seria dependência nova, que mexe no manifesto de debug. Por isso a verificação é uma captura de tela do `qa-publicacao`, anexada a `work/0012-pausa-troca-modo/evidencias/`. Roteiro reproduzível sem mexer no modelo:

1. Gerar o APK na árvore principal (o modelo real, não o ponteiro LFS) e instalar.
2. `adb shell pm revoke io.github.gigioderico.tribuna.debug android.permission.RECORD_AUDIO`. A revogação mata o processo; abra o app de novo.
3. No Editor, cole um texto de `etapa0/textos/`, escolha Constante e toque Iniciar. Pause e toque "Mudar para Modo Voz".
4. `startCapture` falha, o motor continua em Ready e o aviso aparece. Capture a tela e meça os alvos de toque, que devem ter 48 dp ou mais (Layout Inspector ou `uiautomator dump`).
5. Toque "Usar só o modo Constante": o aviso some e o modo fica Constante.
6. Devolva a permissão (`pm grant`), volte para Voz e toque "Tentar de novo": o aviso some.

**Commit:** um só, quando o humano pedir, com os arquivos adicionados por caminho. Nunca use `git add -A` (o modelo real em `model-pt/` não pode entrar). Sugestão: `fix(viewmodel,ui): microfone na troca de modo e no Encerrar (TRD Máquina de estados §Troca de modo na pausa, §Encerrar)`.

## Quebras propositais (Q2)

O arquiteto aplicou cada quebra numa cópia descartável, e as 14 ficaram vermelhas. A lista completa, com os testes que caem, está em `evidencias/prova-do-plano/quebras-app.txt`. O QA repete ao menos Q1 a Q6, que são as do AC19.

| Quebra | Fica vermelho (exemplo) |
|---|---|
| Q1: tirar o `StopCapture` de `ModeChanged(Constant)` | `modeChanged_voiceToConstantInPaused_…`, `sondaDoRevisor_…` e as 3 `microfone_*` |
| Q2: tirar o `StopCapture` de `End` no modo Constante | `end_closesSessionAndCaptureInBothModes` |
| Q3: inverter `ResetPosition`/`StartCapture` | `modeChanged_constantToVoiceInPaused_repositionsBeforeOpeningTheMicrophone` |
| Q4: tirar a guarda de `Ready` no executor de `StartCapture` | `constanteParaVoz_comMotorFalho_…`, `constanteParaVoz_comMotorPreparando_…` e mais 7 |
| Q5: `ModeChanged(Voice)` emite `StartCapture` em Idle | `modeChanged_inIdle_…`, `trocarDeModoNoEditor_naoTocaOMicrofone` |
| Q6: tirar o filtro de sessão do `Partial` | `voltaParaVoz_falaDaSessaoAntigaNaoMoveOCursor` e `reiniciarNoFim_parciaisAtrasados…` (0010) |
| X1: sem `closeOrphanCapture()` | as 2 `iniciarEmVoz_com…Orfa_*` |
| X2: `onActivityStop` sem `micRetryRequest++` | `tentarDeNovoNaPausa_segundoPlanoDuranteOPreparo_…` |
| X3: "Tentar de novo" sem `prepare()` em Failed | 6 testes `tentarDeNovo*` |
| X4: "Tentar de novo" sem esperar `Preparing` | `tentarDeNovoDuasVezes_preparaUmaVezEAbreOMicrofone` |
| X5: `ModeChanged(Voice)` sem `ResetPosition` | `modeChanged_constantToVoiceInPaused_…` |
| X6: `End` com `StopCapture` antes de `EndSession` | `end_closes…` e 5 testes de ViewModel |
| X7: mesmo modo repete os efeitos | `modeChanged_toTheCurrentMode_hasNoEffect` |
| X8: aviso sem conferir o modo | `avisoDaPausa_…`, `usarSoConstanteNaPausa_…` |

## Decisões

- **D-A. Evento leva o cursor.** `ModeChanged(newMode, cursor)` obrigatório, como `Start(tokenIndex)`: a máquina é pura e não conhece o cursor (AC2).
- **D-B. Guarda de `Ready` no executor, não na máquina.** A máquina não conhece o motor. O executor serve tanto ao Start quanto à troca para Voz.
- **D-C. Defesa do AC16 no `startFrom` (`closeOrphanCapture`), fechando e reabrindo.** Só aceitar `Capturing` no executor não cobre uma sessão órfã (`beginSession` lançaria, ou cairia em Paused, o caso c, pior para o orador). Fechar e reabrir dá sessão nova e limpa.
- **D-D. Contador próprio `micRetryRequest`** (ver Tarefa 4). `startRequest` não muda de comportamento.
- **D-E. Aviso dentro do `PauseOverlay`**, sem um segundo painel sobreposto. Mantém Encerrar e Reiniciar e evita toque vazando para o painel de baixo.
- **D-F. "Usar só o modo Constante" na pausa = `changeMode(Constant)`.** É o mesmo caminho do AC1.
- **D-G. Com o motor em `Preparing`, a troca para Voz não mexe em `micAvailable`.** O coletor de estado decide: Preparing deixa o aviso falso, Failed deixa verdadeiro. Ao chegar a Ready, Retomar abre normalmente (AC11).
- **D-H. AC17 por captura de tela do QA**, sem dependência nova de teste de UI.
- **D-I. `End` em Idle** também emite `EndSession, StopCapture`. Isso é inofensivo pelas guardas do executor e fecha qualquer resto.

## Riscos

- **OPR-074 (b).** O coletor de `speechEngine.state` reescreve `micAvailable = state != Failed` a cada transição. Quando a captura falha no `VoskEngine`, o motor fica em `Ready` sem transição, e o falso se mantém (coberto por `tentarDeNovoNaPausa_depoisDeFalhaDeCaptura_abreOMicrofone`). Se a captura cair no meio (`captureLost`: Ready e depois `Error(null)`), o aviso pode piscar. Não é desta tarefa; o OPR-074 fica aberto.
- **Posição na volta para Voz no aparelho (OPR-072).** O reposition usa o cursor do ViewModel, que o modo Constante não atualiza. Teste verde não quer dizer posição certa no aparelho. O QA não deve reprovar por isso; o registro já cobre.
- **`VoskEngine.prepare()` não pode ser cancelado** (memória da 0010). Por isso a desistência usa contador, não `Job.cancel()`.
- **Se o Vosk não se comportar como o plano supõe** (ex.: `startCapture` sem permissão lançar em vez de emitir `Error(null)` e ficar em Ready, como em `VoskEngine.kt:73-77` hoje), pare. Registre a saída do logcat (sem texto do discurso) e escale ao arquiteto. Não ponha `try/catch` em volta de `startCapture` no ViewModel sem plano.
- **Build concorrente com a 0011:** ver Ordem e paralelismo.

## Prova do plano

Em 2026-12-19, numa cópia descartável de `1a09e66` (no scratchpad, fora do repositório), com o patch de testes e uma implementação que segue as Tarefas 2 a 5:

- Na Tarefa 1: 21 erros de compilação.
- Na Tarefa 2: 85 testes, 16 falhas.
- No fim: `testDebugUnitTest lint ktlintCheck verifyMergedManifest assembleDebug` terminou com `BUILD SUCCESSFUL`, 85 testes no `:app` e 134 no `:core`, zero falhas.
- As 14 quebras deram vermelho.
- `git apply --check` do `testes-app.patch` passa na árvore principal.

Nenhum arquivo do repositório fora de `work/0012-pausa-troca-modo/` foi alterado pelo arquiteto.

Não provado: tela no aparelho (AC17), voz humana e o APK com o modelo real.

---

## Registro da construção (preenchido pelo agente de construção)

**Agente:** interface · **Commit(s):** <hash>

- Feito: <...>
- Testes criados: <...>
- Desvios do plano e motivo: <nenhum | ...>
- Comandos rodados e resultado: <...>
