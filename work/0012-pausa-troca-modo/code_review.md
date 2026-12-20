**Veredito: APROVADO**

# Revisão — 0012-pausa-troca-modo

**Revisor:** revisor · **Data:** 2026-12-19 · **Base do diff:** `1a09e66` → árvore de trabalho não commitada (7 arquivos do app, 2 de teste)

Escopo revisado: `git diff` de `app/src/main` e `app/src/test` mais o arquivo novo `PrompterPausaTrocaModoTest.kt`. `work/` e `registers/` ficaram fora, exceto para conferir o patch de testes do plano.

## Regras inegociáveis

| Regra | Verificado como | Resultado |
|---|---|---|
| Só `RECORD_AUDIO` no manifesto mesclado | `./gradlew.bat --offline ... verifyMergedManifest --rerun-tasks` (saída abaixo). Também li os dois manifestos mesclados em `app/build/intermediates/merged_manifest/{debug,release}/.../AndroidManifest.xml`: cada um tem um só `uses-permission`, `android.permission.RECORD_AUDIO` | OK |
| Texto não persiste nem vai para log | Li o diff inteiro. `ModeChanged.cursor` é `Int`. O `PauseOverlay` recebe `Boolean` e callbacks. `grep "Log\.\|println\|rememberSaveable\|SavedStateHandle"` em `app/src/main/kotlin` não acha nada. As mensagens dos testes imprimem só estado do motor, modo, fase e índices | OK |
| Áudio não gravado fora de `etapa0/` | O diff não toca `speech/`. O único caminho novo de abertura é `retryVoiceInPause` (`PrompterViewModel.kt:176-194`), que só abre a captura em Paused no modo Voz. O áudio vai ao reconhecedor e é descartado. Os outros caminhos novos fecham o microfone | OK |
| `align/` sem Android | O diff não toca `align/`. `grep "^import android\.\|^import androidx\."` em `core/src/main/kotlin/.../align` não acha nada (rc=1) | OK |
| Contratos do TRD inalterados | `ReadingEvent`, `SideEffect` e `TransitionResult` não aparecem no TRD: o plano mostra o grep com rc=1, e a 0010 registrou o mesmo. `PrompterUiState` e `ReadingPhase` não mudam: entra só a extensão `voiceUnavailableInPause`. `SpeechEngine`, `SpeechEvent` e `SessionId` estão fora do diff | OK |
| `SessionId` preso ao reconhecedor | Nenhum callback novo lê "sessão atual". `closeOrphanCapture` só zera `activeSessionId` depois do `endSession` (`:203-206`). Os filtros de `Partial`, `Final` e `Error` não mudam. As quebras R17, R18 e R19 ficaram vermelhas (abaixo) | OK |
| Cursor nunca abaixo de `highWater − 3` | O único movimento novo é `ResetPosition(cursor)` na volta para Voz, que é `reposition` e pode mover o cursor livremente. Ele usa o cursor atual: R04 e R05 ficaram vermelhas | OK |
| Só Compose | `PauseOverlay` continua em Compose. A string nova é recurso em `strings.xml`, não layout | OK |

## Spec e plano

| AC | Implementação | Teste |
|---|---|---|
| AC1 | `ReadingStateMachine.kt:178-187` | `modeChanged_voiceToConstantInPaused_…` |
| AC2 | `:185`, `PrompterViewModel.kt:168` | `modeChanged_constantToVoiceInPaused_…` (lista exata) |
| AC3 | `:169-171` | `modeChanged_toTheCurrentMode_hasNoEffect` |
| AC3b | `:173-176`, ramo `else` | `modeChanged_inIdle_…`, `modeChanged_inFinished_isIgnored`, `trocarDeModoNoEditor_naoTocaOMicrofone` |
| AC4 | `:162-165` | `end_closesSessionAndCaptureInBothModes` (3 fases × 2 modos) |
| AC5 | Máquina, mais `closeOrphanCapture` | `sondaDoRevisor_…` |
| AC6 | idem | 3 testes `microfone_*`, com conferência depois de cada ação |
| AC7 | Executor de `StartCapture` (`:245-256`) | `constanteParaVoz_comMotorPronto_…` |
| AC8 | Filtros existentes | `voltaParaVoz_falaDaSessaoAntigaNaoMoveOCursor` (3 Partial e 1 Final da sessão A, depois a sessão B avança) |
| AC9 | `ResetPosition(cursor)` | `idaEVoltaNaPausa_preservaAPosicao` (P = 10) |
| AC10 | Guarda de `Ready` | `constanteParaVoz_comMotorFalho_…` |
| AC11 | Guarda de `Ready` | `constanteParaVoz_comMotorPreparando_…` |
| AC12 | `PrompterUiState.kt:54-55` | `avisoDaPausa_…` (6 casos); os testes da 0010 rodam sem edição |
| AC13 | `retryVoiceInPause` | 4 testes `tentarDeNovo*` |
| AC14 | Contador `micRetryRequest` mais a guarda de fase e modo | 3 testes `…DuranteOPreparo_…` |
| AC15 | `TribunaApp.kt:101`, que chama `changeMode(Constant)` | `usarSoConstanteNaPausa_…` |
| AC16 | `closeOrphanCapture` (`:200-210`) no `startFrom` | 6 testes `iniciarEmVoz_*`. O caso (c) é `tentarDeNovoNaPausa_depoisDeFalhaDeCaptura_…` |
| AC17 | `PauseOverlay.kt:96-150`: botões com `heightIn(min = 48.dp)` (`:120`, `:141`), textos em `strings.xml` | **Não verificado aqui.** A captura de tela fica com o QA no aparelho, como o plano diz (D-H) |
| AC18 | — | Gates verdes (abaixo). Nenhum teste existente foi editado: o diff de `ReadingStateMachineTest` só acrescenta linhas |
| AC19 | — | As 6 quebras do spec ficaram vermelhas (abaixo) |

**Desvios do plano.** O construtor seguiu o código literal do plano, mas não rodou o vermelho de comportamento (Tarefa 2) na árvore. Conferi que os testes da árvore são exatamente o patch que o arquiteto provou: `git apply -R --check work/0012-pausa-troca-modo/evidencias/prova-do-plano/testes-app.patch` passa. Assim, o vermelho de 16 falhas em `evidencias/prova-do-plano/vermelho-comportamento.txt` vale para estes testes. Somado às 34 quebras próprias abaixo, o desvio está compensado. Também não há previews novos: o plano não pedia.

## Testes (Q2 e Q3)

As quebras foram aplicadas na árvore principal por script, uma de cada vez e com `test-results` apagado antes. O script restaura o conteúdo exato de cada arquivo num `finally`; não usei `git checkout`, que apagaria o trabalho não commitado. No fim, o `sha1sum -c` dos 3 arquivos de `viewmodel/` contra o backup feito antes deu OK. Comando de cada rodada: `gradlew.bat --offline -q :app:testDebugUnitTest --continue`.

**As 6 do AC19, todas vermelhas:**

| Quebra | Resultado |
|---|---|
| R02: sem `StopCapture` em `ModeChanged(Constant)` | VERMELHO (5): `modeChanged_voiceToConstantInPaused_…`, `sondaDoRevisor_…`, 3 `microfone_*` |
| R01: `End` em Constante só com `EndSession` | VERMELHO (1): `end_closesSessionAndCaptureInBothModes` |
| AC19-3: `StartCapture` antes de `ResetPosition` | VERMELHO (1): `modeChanged_constantToVoiceInPaused_…` |
| AC19-4: guarda de `Ready` trocada por `if (true)` | VERMELHO (9): `constanteParaVoz_comMotorFalho/Preparando`, 6 `tentarDeNovo*`, `usarSoConstante…` |
| R03a: `ModeChanged(Voice)` em Idle emite `StartCapture` | VERMELHO (2): `trocarDeModoNoEditor_…`, `modeChanged_inIdle_…` |
| R19: sem filtro de sessão no `Partial` | VERMELHO (2): `voltaParaVoz_…`, `reiniciarNoFim_parciaisAtrasados…` |

**Variantes e guardas, além do AC19:**

| Quebra | Resultado |
|---|---|
| R03b: Idle → Constante emite `StopCapture` | VERMELHO (1) |
| R04: `ResetPosition(0)` na volta para Voz | VERMELHO (3) |
| R05: `changeMode` passa cursor 0 | VERMELHO (2): `idaEVolta…`, `voltaParaVoz…` |
| R06: guarda `!= Capturing` no lugar de `== Ready` | VERMELHO (9) |
| R06b: guarda `!= Failed && != Capturing` (deixa passar `Preparing`) | VERMELHO (1): `constanteParaVoz_comMotorPreparando_…` |
| R07: `StartCapture` sem atualizar `micAvailable` | VERMELHO (2) |
| R10: `closeOrphanCapture` sem `endSession` | VERMELHO (1) |
| R10b: `closeOrphanCapture` só no ramo `Ready` | VERMELHO (2) |
| R15: retry sem contador | VERMELHO (1): `…segundoPlanoDuranteOPreparo_…` |
| R17: sem filtro de sessão no `Error` | VERMELHO (1): `reiniciarNoFim_erroDaSessaoAntigaNaoPausaALeitura` (0010) |
| R18: sem filtro de sessão no `Final` | VERMELHO (5) |
| R22: retry chama `prepare()` também em `Ready` | VERMELHO (1) |
| R25: `ModeChanged` em Reading ou Finished aplica o modo | VERMELHO (1) |
| R26: volta para Voz também emite `BeginSession` | VERMELHO (6) |
| R27: aviso sem conferir a fase | VERMELHO (1) |
| R28: aviso sem conferir `micAvailable` | VERMELHO (4) |
| P1: R11 + R13 (`endReading` sem `micRetryRequest++` e retry sem conferir a fase) | VERMELHO (1): `…encerrarDuranteOPreparo_…` |
| P2: R12 + R14 (`changeMode` sem `micRetryRequest++` e retry sem conferir o modo) | VERMELHO (1): `…trocarParaConstanteDuranteOPreparo_…` |
| R08: `closeOrphanCapture` sem guarda de fase | **VERDE** |
| R08b: `closeOrphanCapture` só em Idle (sem Finished) | **VERDE** |
| R09: `closeOrphanCapture` sem `activeSessionId = null` | **VERDE** |
| R11, R12, R13, R14 sozinhas; R15b (só contador, sem fase e modo) | **VERDE**. São redundância: os pares P1 e P2 ficam vermelhos |
| R16: retry sem guarda de entrada | **VERDE** |
| R23: retry não prepara com o motor em `Idle` | **VERDE** |

Os verdes estão no achado 1. Nenhum deles cobre caso que um AC desta tarefa exija.

**Q3, contagem mínima.** O AC8 usa 3 parciais e 1 final, e o cursor sai de P = 10, de modo que a retomada até W não mascara a quebra. O AC9 exige P ≥ 10 (`assertTrue(p >= 10)`). Os testes `microfone_*` conferem o motor depois de cada ação. O AC14 confere `capturas == 0` e o motor em `Ready`, e não só a fase. A tabela do AC12 tem 6 casos.

## Gates (saída real, `--rerun-tasks`, 76 tarefas executadas)

```
./gradlew.bat --offline testDebugUnitTest lint ktlintCheck verifyMergedManifest --rerun-tasks   (rc=0)
verifyDebugMergedManifest: OK ...\merged_manifest\debug\processDebugMainManifest\AndroidManifest.xml -> android.permission.RECORD_AUDIO
verifyReleaseMergedManifest: OK ...\merged_manifest\release\processReleaseMainManifest\AndroidManifest.xml -> android.permission.RECORD_AUDIO
BUILD SUCCESSFUL in 1m 7s
76 actionable tasks: 76 executed
XML de testes gerados nesta rodada: tests 219 (app 85 + core 134), skipped 0, failures 0, errors 0
lint-results-debug.txt: 2 avisos, os mesmos de antes (DataExtractionRules, ObsoleteSdkInt)
```

## Achados

| # | Severidade | Arquivo:linha | Achado | Evidência | O que resolve |
|---|---|---|---|---|---|
| 1 | MENOR | `PrompterViewModel.kt:177-178`, `:183`, `:200-206` | Algumas guardas defensivas não têm teste. São elas: a guarda de fase de `closeOrphanCapture` (inclusive o ramo `Finished`), o `activeSessionId = null` dentro dela, a guarda de entrada de `retryVoiceInPause` e o `prepare()` com o motor em `Idle` no retry. Nenhuma sequência do app chega a esses casos. O `startFrom` só é chamado em Idle (Editor e painel de falha) ou em Finished, onde o `Finish` já fechou a sessão e a captura. O motor só fica em `Idle` antes do `prepare()` do `init`. | R08, R08b, R09, R16 e R23 ficaram verdes. `grep changeMode/startReading` em `ui/` confirma os chamadores | Teste que monte o estado direto no motor (como `iniciarEmVoz_comCapturaOrfa_…`) para cada guarda, ou tirar a guarda morta. Registrado como **OPR-076** (dono: interface) |
| 2 | MENOR | `PrompterViewModel.kt:67-71` com `:186-188` | Durante o `prepare()` do "Tentar de novo", o motor passa por `Preparing`. O coletor faz `micAvailable = state != Failed`, o aviso some e "Continuar Leitura" aparece enquanto o preparo corre. Se o orador tocar, o `BeginSession` falha e volta a Paused com o aviso, e o retry abre a captura em seguida. Nada quebra e nenhuma regra é violada, mas a tela pisca. É o mesmo problema de fonte de `micAvailable` do OPR-074 (b). | Leitura do código. No `VoskEngine`, o `prepare()` com o modelo real leva segundos | Resolver junto com o OPR-074 (b). Acrescentei uma nota no OPR-074 |
| 3 | MENOR (informativo) | `registers/opr_register.md`, OPR-068 (a) | O OPR-068 (a) diz que o `Error` de sessão antiga não tem teste. Hoje a quebra R17 fica vermelha em `PrompterInicioEFimTest.reiniciarNoFim_erroDaSessaoAntigaNaoPausaALeitura`. | Resultado de R17 acima | Atualizar o OPR-068. Acrescentei uma nota de status; quem fecha é o dono (qa-publicacao) |

Nenhum achado bloqueante ou importante.

**Corridas pedidas pelo orquestrador, por leitura e por teste:**
- **Encerrar durante o "Tentar de novo".** O contador e a fase barram, cada um sozinho (P1). Encerrar → Iniciar → nova pausa também fica protegido, porque o pedido velho não bate com o contador.
- **Trocar de modo durante o retry.** O contador e o modo barram (P2). Constante → Voz de novo durante o preparo: o contador barra, e o microfone abre só ao Retomar, como no AC11.
- **Segundo plano durante o retry.** Só o contador barra, e o teste fica vermelho sem ele (R15).
- **Retomar enquanto o retry espera.** Com `Preparing`, o `BeginSession` volta a Paused. Se o Retomar vencer a corrida depois de `Ready`, a fase passa a `Reading` e a continuação do retry desiste pela guarda de fase. Não há `startCapture` duplo.
- **Rotação.** `onActivityStop(true)` não incrementa o contador, e o retry continua, o que está certo.

**Qualidade.** Os nomes são claros e o KDoc cita o spec. O retry não cancela o `prepare()`, como a memória da 0010 pede (`VoskEngine.prepare` não pode ser cancelado). O escopo é o `viewModelScope`, cancelado no `onCleared`. A duplicação entre o laço de preparo de `startFrom` e o de `retryVoiceInPause` é pequena e foi aceita no plano. Os textos antigos fixos do `PauseOverlay` ("Continuar Leitura", "Mudar para Modo …") são anteriores a esta tarefa.

## Não verificado

- **AC17 no aparelho:** captura de tela e medida dos alvos de 48 dp. Não há aparelho nesta sessão e o app não tem `androidTest`. Pela leitura do código, os botões novos usam `heightIn(min = 48.dp)` sem `maxLines`. Fica com o QA, pelo roteiro do plano (revogar `RECORD_AUDIO` com `pm revoke`).
- **Comportamento do `VoskEngine` real** quando o `startCapture` falha sem permissão: o código emite `Error(null)` e fica em `Ready`, e não lança. Conferi só por leitura (`VoskEngine.kt:68-84`). Falta confirmar no aparelho, com o QA.
- **Voz humana e APK com o modelo real:** fora do escopo do REVIEW.
