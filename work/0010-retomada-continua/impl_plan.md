# Plano — 0010-retomada-continua

**Autor:** arquiteto · **Spec:** `spec.md` (conferido em 2026-12-19) · **Aprovação:** conferida pelo orquestrador em 2026-12-19. A mudança de regra tem aprovação humana de 2026-12-19 (`change_impact_analysis.md`).

## Resumo

A retomada passa a ter duas buscas: perto, com *k* palavras, e até W, com quatro palavras. O `PrompterViewModel` passa a guardar a posição entre leituras, a reiniciar a partir do fim, a mostrar a falha de preparo e a esperar 2 s antes de "Fim". `motor-voz` (Parte A, `core/`) e `interface` (Parte B, `app/`) trabalham em paralelo, em árvores separadas e em arquivos disjuntos.

**Restrições globais:** nenhuma assinatura de contrato muda; nenhuma dependência, permissão ou chave nova; nenhum teste desativado; strings novas em português, em `strings.xml`. PRD e TRD já estão editados na árvore principal: **não edite os dois**.

## Arquivos que mudam

| Arquivo | Mudança | Requisito / seção do TRD | Agente |
|---|---|---|---|
| `core/src/main/.../align/Aligner.kt` | `recover` com duas buscas; sai `sentenceStarts` | §Alinhamento 4 | motor-voz |
| `core/src/main/.../align/AlignConstants.kt` | `RECOVERY_DISTINCTIVE_WORDS = 2`; comentário de `RECOVERY_WORDS` | §Alinhamento 4 | motor-voz |
| `core/build.gradle.kts` | Propriedade `tribuna.eventos` | AC1 a AC4 | motor-voz |
| `core/src/test/.../align/AlignerRetomadaTest.kt`, `AlignerBoundaryTest.kt`, `AlignerTrajectoryTest.kt` | Destinos da tabela abaixo; casos novos | AC5 a AC8 | motor-voz |
| `core/src/test/.../align/ReproducaoVoskTest.kt` (novo) | Reprodução fixa | AC1 a AC4 | motor-voz |
| `etapa0/eventos/retomada-0010/*.txt` (30 novos) | Cópia de `evidencias/eventos/` | Spec, Restrições | motor-voz |
| `app/src/main/.../viewmodel/PrompterViewModel.kt` | Iniciar, reiniciar, falha, espera de 2 s | Máquina de estados | interface |
| `app/src/main/.../viewmodel/ReadingStateMachine.kt` | `ReadingEvent.Start(tokenIndex)` | Máquina de estados | interface |
| `app/src/main/.../viewmodel/PrompterUiState.kt` | Só a extensão `voicePrepareFailed`; a `data class` não muda | AC12 | interface |
| `app/src/main/.../ui/navigation/TribunaApp.kt`, `ui/prompter/PrompterScreen.kt` | Ligações; barra de fim | AC11, AC12, AC15 | interface |
| `app/src/main/.../ui/prompter/VoicePrepareFailedOverlay.kt` (novo), `app/src/main/res/values/strings.xml` (novo) | Mensagem e dois botões | AC12, AC13 | interface |
| `app/src/test/.../viewmodel/PrompterInicioEFimTest.kt` (novo), `ReadingStateMachineTest.kt` | Testes da Parte B | AC9 a AC12, AC15 | interface |

## Ordem e paralelismo

Dois builds na mesma árvore disputam `.gradle/` e `build/`. Pior: com o `core` no vermelho ou sem compilar, o `:app` também cai. Por isso, uma árvore por agente e um Gradle por árvore.

**Preparo (orquestrador), na raiz do repositório:**

```bash
git worktree add --detach .tools/worktrees/0010-interface HEAD
```

- `motor-voz` usa a árvore principal. `interface` usa `.tools/worktrees/0010-interface`, que o `.gitignore` já ignora.
- A Parte B não depende da A: os 50 testes do app passam com o `Aligner` atual e com o novo.
- A worktree não tem PRD, TRD nem `work/0010-*` desta tarefa. A `interface` lê esses arquivos pela árvore principal.
- Durante o paralelo, `motor-voz` só roda tarefas `:core:*` e `interface` só roda `:app:*`. `lint` e o conjunto completo rodam uma vez, depois da junção.
- Não abra um terceiro build: cada daemon pode usar até 4 GB.

**Ambiente, em cada shell.** Aspas e barras assim no Git Bash; não leia `local.properties`:

```bash
P=C:/Users/giorg/Projetos/Tribuna
export JAVA_HOME="$P/.tools/jdk/jdk-21.0.6+7" ANDROID_HOME="$P/.tools/android-sdk" GRADLE_USER_HOME="$P/.tools/gradle_home"
```

**Junção (orquestrador), com as duas partes verdes:**

```bash
git -C .tools/worktrees/0010-interface add -N .
git -C .tools/worktrees/0010-interface diff --binary HEAD > .tools/0010-interface.patch
git apply --stat .tools/0010-interface.patch   # só arquivos da Parte B
git apply --check .tools/0010-interface.patch && git apply .tools/0010-interface.patch
```

Depois, rode a Verificação na árvore principal. Remova a worktree só depois do commit.

## Parte A — motor-voz (árvore principal)

### A1. Testes e entrada, no vermelho

- [ ] Copie a entrada e aplique os testes:

```bash
mkdir -p etapa0/eventos/retomada-0010
cp work/0010-retomada-continua/evidencias/eventos/*.txt etapa0/eventos/retomada-0010/
git apply work/0010-retomada-continua/evidencias/prova-do-plano/testes-core.patch
./gradlew.bat --offline :core:test --continue
```

- [ ] Confira o vermelho: **133 testes, 10 falhas**, com `leitura Conservador: 1/30` na saída. As falhas são estas; cole a saída no registro:
  - `AlignerRetomadaTest`: `aposFalhaUmaPalavraIsoladaNaoMoveOCursor`, `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte`, `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem`, `aposFalhaSequenciaRepetidaAteWMantemOCursor`, `aposFalhaPalavrasComunsNaoRetomamAteW`.
  - `AlignerTrajectoryTest`: `puloDentroDeWT01_retomaNaQuartaPalavra`.
  - `AlignerBoundaryTest`: `retomadaConsideraCandidatosAteW`, `recuperacaoNaPosicaoAtualConfirmaOPontoSemMoverOCursor`.
  - `ReproducaoVoskTest`: `leitura_chegaAoFimSemParadaLonga`, `falaAlheia_temSaltoLimitado`.

  `aposFalhaRetomadaNaoRecuaAlemDeHighWaterMenos3` já passa: é guarda contra regressão.

### A2. Conferência do piso (spec, Condições da reprodução)

O arquiteto já rodou o protótipo sem alteração. A saída, em `evidencias/prova-do-plano/piso-conferido.txt`, é idêntica à do diagnóstico. O piso vale como está; não é preciso repetir.

### A3. `Aligner.recover`

- [ ] Em `AlignConstants`: `const val RECOVERY_DISTINCTIVE_WORDS = 2`, com KDoc "PROVISÓRIO (0010)" e "calibrar com voz humana no aparelho".
- [ ] Em `Aligner.kt`, apague `sentenceStarts` e troque o corpo de `recover` (mesma assinatura):

```kotlin
if (heard.size < params.k) return state.copy(lastMove = Move.Stay, score = 0.0)
val recent = heard.takeLast(params.k)
val near = window.map { score(it, recent) }
val local = near.filter(::isStrong).singleOrNull()
if (local != null && recent.any(::isDistinctive)) return move(state, local, Move.Recovery)

var ahead = emptyList<Match>()
if (heard.size >= RECOVERY_WORDS && heard.count(::isDistinctive) >= RECOVERY_DISTINCTIVE_WORDS) {
    ahead = (window.first..minOf(state.cursor + params.window, tokens.lastIndex)).map { score(it, heard) }
    val distant = ahead.filter(::isStrong).singleOrNull()
    if (distant != null) return move(state, distant, Move.Recovery)
}
return stayLost(state, (near + ahead).maxOfOrNull { it.similarity } ?: 0.0)
```

A última linha é a única diferença para o protótipo: o `score` da falha continua sendo o maior das duas buscas. `advance`, `reposition` e `score` não mudam.

- [ ] `./gradlew.bat --offline :core:test :core:ktlintCheck` termina com `BUILD SUCCESSFUL`, 133 testes e estes números:

```
0010 leitura Conservador: 29/30, falhas [T04-snr8], parada 123 eventos
0010 leitura Normal: 30/30, falhas [], parada 98 eventos
0010 leitura Ágil: 30/30, falhas [], parada 98 eventos
0010 alheio Conservador: 0/180 acima de 5, maior 4, menor 0
0010 alheio Normal: 14/180 acima de 5, maior 27, menor 0
0010 alheio Ágil: 18/180 acima de 5, maior 27, menor -3
```

### Testes antigos que mudam (AC8)

O protótipo quebra 7 dos testes existentes; as saídas reais estão em `evidencias/prova-do-plano/suite-contra-prototipo.txt`.

| Teste antigo | Destino | Motivo |
|---|---|---|
| `aposFalhaUmaPalavraDaMesmaFraseRetomaALeitura` | `aposFalhaUmaPalavraIsoladaNaoMoveOCursor` | Regra revogada, listado no AC8 |
| `aposFalhaOutraFraseProximaDependeDeToque` | `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte` | Regra revogada, listado no AC8 |
| `retomadaNaoConsideraCandidatoDistante` | `retomadaConsideraCandidatosAteW` | Regra revogada, listado no AC8 |
| `saltoDentroDaJanelaAntigaT01_mantemOCursor` | `puloDentroDeWT01_retomaNaQuartaPalavra` | **Não listado no AC8.** Fixa a mesma regra revogada: pulo menor que W exigia toque. O pulo além de W continua coberto por `puloDeParagrafoT05_aguardaReposicionamento`, sem mudança |
| `recuperacaoNaPosicaoAtualMantemAPerdaDeAlinhamento` | `recuperacaoNaPosicaoAtualConfirmaOPontoSemMoverOCursor` | A regra aprovada só pede candidato forte e único. O cursor não anda |
| `recuperacao_saltaParaOTokenLogoDepoisDeHighWater`, `recuperacao_limiarLongoIgualPassa` | Intactos | O código foi ajustado (última linha de `recover`) |

Também muda uma linha de `ReadingStateMachineTest`, na Parte B: `ReadingEvent.Start` vira `ReadingEvent.Start(tokenIndex = 0)`. As asserções são as mesmas.

## Parte B — interface (worktree)

### B1. Testes, no vermelho

- [ ] Na worktree:

```bash
git apply C:/Users/giorg/Projetos/Tribuna/work/0010-retomada-continua/evidencias/prova-do-plano/testes-app.patch
./gradlew.bat --offline :app:testDebugUnitTest
```

- [ ] Confira o vermelho: 12 erros de compilação, todos por `restartReading`, `startInConstantMode`, `voicePrepareFailed` ou `Start(tokenIndex)`. O vermelho de comportamento vem das quebras propositais (seção Q2).

### B2. Máquina de estados

- [ ] `data class Start(val tokenIndex: Int) : ReadingEvent`. A partir de Idle ou Finished, os efeitos são, nesta ordem:
  - Voz: `ResetPosition(tokenIndex)`, `StartCapture`, `BeginSession`.
  - Constante: `ResetPosition(tokenIndex)`.

A posição vem antes do microfone: se a captura falhar, a tela já está na palavra certa.

### B3. `PrompterViewModel`: iniciar, reiniciar e ajuste

- [ ] `updateAlignerParams` vira `rebuildAligner()`, que só recria o `Aligner` e não toca `alignState`. `setText` continua zerando `alignState`. O coletor de ajustes chama só `rebuildAligner()`.
- [ ] `fun startReading()` chama `startFrom(0)` se `cursor >= tokens.lastIndex`; senão, `startFrom(cursor)`.
- [ ] `fun restartReading()` chama `startFrom(0)` em `Finished`. Nas outras fases, `reposition(0)` e `resumeReading()`, como hoje.
- [ ] `fun startInConstantMode()` chama `changeMode(ScrollMode.Constant)` e `startReading()`.
- [ ] `private fun startFrom(tokenIndex: Int)` recebe o corpo atual de `startReading`, com uma guarda:
  - `private var startRequest = 0`; cada `startFrom` faz `val request = ++startRequest`, e `endReading` também incrementa.
  - Depois do `prepare()`, só despacha `Start` se `request == startRequest` e o motor estiver em `Ready`.
  - **Não cancele a corrotina.** Cancelar no meio de `VoskEngine.prepare()` deixa o motor em `Preparing` para sempre, e o próximo Iniciar espera sem fim.
- [ ] Em `dispatch`, quando o evento é `Start` e a fase anterior é `Finished`, zere `elapsedMs` e `warning` na mesma atualização da fase.

### B4. `PrompterViewModel`: 2 s no último token

- [ ] `private const val FINISH_DELAY_MS = 2_000L` e `private var finishJob: Job?`.
- [ ] `private fun manageFinish()`, chamada no fim de `dispatch` (depois de `manageTimer`) e no fim de `advanceCursor`, no lugar do encerramento imediato:
  - Condição: fase `Reading`, modo Voz, `tokens` não vazio e `cursor >= tokens.lastIndex`, lidos de `_uiState.value`.
  - Fora da condição: cancela `finishJob` e atribui `null`.
  - Na condição, sem job: abre um com `delay(FINISH_DELAY_MS)`, atribui `null` a `finishJob` e chama `finishReading()`.
  - Na condição, com job: não faz nada. É isso que impede uma fala nova de reiniciar a contagem.

Nos testes, use `advanceTimeBy` e `runCurrent`. `advanceUntilIdle` não termina, porque o cronômetro é um laço sem fim.

### B5. Tela

- [ ] Em `PrompterUiState.kt`, com KDoc que explique a derivação:

```kotlin
val PrompterUiState.voicePrepareFailed: Boolean
    get() = phase is ReadingPhase.Idle && mode == ScrollMode.Voice && !micAvailable
```

- [ ] `strings.xml`: `voice_prepare_failed` = "Não foi possível preparar o reconhecimento de voz."; `voice_prepare_retry` = "Tentar de novo"; `voice_prepare_use_constant` = "Usar só o modo Constante".
- [ ] `VoicePrepareFailedOverlay(theme, onRetry, onUseConstantMode, modifier)`, com o visual do `PauseOverlay`. Os botões usam `heightIn(min = 48.dp)`, sem altura fixa nem `maxLines`, para a fonte grande do sistema não cortar o texto.
- [ ] `PrompterScreen` ganha `onRetryVoice` e `onUseConstantMode` e mostra o painel quando `uiState.voicePrepareFailed`.
- [ ] Em `PrompterScreen`, `isAtEnd` no modo Voz vale só em `Finished`. No modo Constante continua como hoje (cursor no último token). Sem isso, a barra "Fim do Discurso" apareceria durante os 2 s.
- [ ] `TribunaApp`: `onRestart = restartReading()`, `onRetryVoice = startReading()`, `onUseConstantMode = startInConstantMode()`.
- [ ] `./gradlew.bat --offline :app:testDebugUnitTest :app:ktlintCheck` termina com `BUILD SUCCESSFUL` e 50 testes.

## Cobertura dos critérios

| AC | Teste ou comando |
|---|---|
| AC1, AC2 | `ReproducaoVoskTest.leitura_chegaAoFimSemParadaLonga`, `entrada_temOsTrintaArquivos`; vermelho com `6943ef1` em A1 |
| AC3, AC4 | `ReproducaoVoskTest.falaAlheia_temSaltoLimitado`; os números do teste são o piso |
| AC5 | `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem`, `retomadaConsideraCandidatosAteW` |
| AC6 | `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte` |
| AC7 | `aposFalhaSequenciaRepetidaAteWMantemOCursor`, `aposFalhaPalavrasComunsNaoRetomamAteW`, `aposFalhaUmaPalavraIsoladaNaoMoveOCursor`, `aposFalhaRetomadaNaoRecuaAlemDeHighWaterMenos3`, `menorFolga` na reprodução |
| AC8 | Tabela "Testes antigos que mudam" |
| AC9 | `iniciarDepoisDoFim_comecaDoInicio`, `iniciarComOCursorNoUltimoToken_semTerPassadoPorFinished_comecaDoInicio` |
| AC10 | `leituraInterrompida_voltaAMesmaPalavra_mesmoComAjusteNoMeio`, `leituraInterrompidaDepoisDeFalha_avancaComAProximaFala`, `ajusteDuranteALeitura_naoPerdeOPonto` |
| AC11 | `reiniciarNoFim_abreLeituraNova`, `reiniciarNaPausa_naoZeraOCronometro`, `start_fromFinished_resetsPositionBeforeOpeningTheMicrophone` |
| AC12 | As três `falhaAoPreparar_*`, `falhaDeCapturaNaoMostraFalhaDePreparo`, `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` |
| AC13 | `grep -n 'voice_prepare' app/src/main/res/values/strings.xml`; o painel só recebe `theme` e dois callbacks, então não tem como mostrar exceção, caminho ou discurso. Visual no aparelho |
| AC14 | Comando da Verificação |
| AC15 | As seis `fim_*` |

## Privacidade (primeira camada)

- **Texto:** continua só no `PrompterViewModel`. `alignState`, `tail` e `finishJob` vivem em memória. O painel de falha não recebe o texto. Nenhum `SavedStateHandle`, `rememberSaveable` ou `Log` novo.
- **Áudio:** nenhum caminho novo. `startRequest` impede que o microfone abra depois de a pessoa sair da tela durante o preparo.
- **Eventos de teste:** são transcrições de T01 a T10 lidos por voz sintética. Ficam em `etapa0/`, fora de `assets` e do APK.
- **Dependências e permissões novas:** nenhuma.
- **Q6:** nenhuma saída nova para texto ou áudio. O `println` da reprodução existe só no teste e imprime contagens e nomes de arquivo.

## Verificação

Na árvore principal, depois da junção:

```bash
./gradlew.bat --offline testDebugUnitTest lint ktlintCheck verifyMergedManifest
./gradlew.bat --offline :app:assembleDebug
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -E 'final.mdl|Gr.fst|retomada-0010'
git diff --stat
```

Sucesso significa:

- `BUILD SUCCESSFUL` nos dois comandos, com 133 testes no `:core` e 50 no `:app`.
- No APK, `final.mdl` com 13549849 bytes e `Gr.fst` com 16007119. Nenhum arquivo `retomada-0010`.
- O diff só tem os arquivos da tabela, mais PRD, TRD, registro, memória dos agentes e `work/0010-*`.

**Commit:** um só, com PRD, TRD, código, testes e eventos, quando o humano pedir. Sugestão: `fix(align,viewmodel): retomada até W e fim de leitura (TRD Motor de voz §Alinhamento 4; Máquina de estados)`.

Adicione os arquivos por caminho, nunca com `git add -A` ou `git add .`. No HEAD o modelo é ponteiro LFS, e na árvore principal estão os arquivos reais; um `add` geral pode pôr cerca de 45 MB de binário no commit. Antes de commitar, `git diff --cached --stat` não pode mostrar nada em `model-pt/`.

## Quebras propositais (Q2)

O arquiteto aplicou cada quebra numa cópia, e todas ficaram vermelhas. O QA repete ao menos C1, C5, V6, V9 e V10. Listas completas em `evidencias/prova-do-plano/quebras-core.txt` e `quebras-app.txt`.

| Quebra | Fica vermelho |
|---|---|
| C1/C2: alcance W + 1 ou W − 1 | `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem` |
| C3: uma palavra não comum basta até W | `aposFalhaPalavrasComunsNaoRetomamAteW` |
| C5: `firstOrNull` no lugar de `singleOrNull` até W | `aposFalhaSequenciaRepetidaAteWMantemOCursor` |
| C8: busca até W sem o piso `highWater − 3` | `aposFalhaRetomadaNaoRecuaAlemDeHighWaterMenos3` |
| V3: ajuste zera a posição | `ajusteDuranteALeitura_naoPerdeOPonto` |
| V6: sem a guarda `startRequest` | `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` |
| V7/V8: 1.999 ms ou 2.001 ms | `fim_soDepoisDeDoisSegundosNoUltimoToken` |
| V9: cada fala reinicia a contagem | `fim_falaQueMantemOUltimoToken_naoReiniciaAContagem` |
| V10: a contagem não é cancelada | `fim_toqueEmOutraPalavraCancela` e outras três |

A quebra C9 não compilou e não conta. O papel dela, provar que a busca até W é necessária, é cumprido pelo vermelho de A1 com o `Aligner` de `6943ef1`.

## Decisões

- **Falha de preparo sem campo novo.** Derivada de `phase`, `mode` e `micAvailable`. Por que não é ambígua: CIA, "A falha de preparo cabe no contrato atual".
- **Posição no ViewModel.** `Start` carrega o índice porque a máquina de estados é pura e não conhece o cursor. `ReadingEvent` não é contrato do TRD.
- **Parâmetros do app repetidos no teste do `core`.** O `:core` não enxerga `resolveSensitivityParams`. `parametrosDoAppSaoOsDaReproducao` trava os mesmos valores no `:app`. Unificar é o OPR-063.
- **Toque no próprio último token** não cancela a contagem: o cursor não saiu dele.
- **Roteiro de uma palavra** termina 2 s depois de Iniciar, mesmo sem fala. É a leitura literal da regra; não vale um caso especial.

## Riscos

- **Voz humana.** Tudo foi medido com voz sintética e ruído branco. O mínimo de duas palavras não comuns é provisório. Se no aparelho houver salto errado, registre os eventos com texto de teste e escale ao arquiteto; não mexa nos limiares.
- **Salto até 27 tokens** com fala alheia parecida (spec, Limite tolerado). Perto do fim, um salto errado agora tem 2 s para ser corrigido por toque ou pausa. O OPR-062 deixa de encerrar na hora, mas o risco não some.
- **Modelo fora do git.** No HEAD, seis arquivos de `app/src/main/assets/model-pt/`, entre eles `final.mdl`, `Gr.fst` e `HCLr.fst`, são ponteiros do Git LFS, sem filtro em `.gitattributes`. A worktree recebe os ponteiros. Os testes unitários não usam o modelo, mas **um APK gerado na worktree não reconhece voz**. APK para teste só sai da árvore principal. O APK publicado tem o mesmo problema (OPR-065, fora desta tarefa).
- **Ida ao segundo plano durante o preparo.** A leitura ainda pode começar com o app fora da tela (OPR-027, já aberto). Esta tarefa não piora nem resolve.
- **Se o piso divergir em A3**, não ajuste o número. Confira a cópia dos 30 arquivos e o `Aligner`; depois de três tentativas, escale.

## Prova do plano

Em 2026-12-19, numa cópia descartável, com os testes deste plano e uma implementação que segue A3 e B2 a B5: `testDebugUnitTest lint ktlintCheck verifyMergedManifest` terminou com `BUILD SUCCESSFUL`, 133 testes no `:core` e 50 no `:app`, zero falhas. Os dois patches passam em `git apply --check` sobre `6943ef1`. Não provado: tela no aparelho, voz humana e o `assembleDebug` com o modelo.

---

## Registro da construção (preenchido pelo agente de construção)

**Agente:** <motor-voz | interface> · **Commit(s):** <hash>

- Feito: <...>
- Testes criados: <...>
- Desvios do plano e motivo: <nenhum | ...>
- Comandos rodados e resultado: <...>
