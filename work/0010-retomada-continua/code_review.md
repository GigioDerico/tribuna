**Veredito: APROVADO** (rodada 2; a rodada 1 foi REPROVADO)

# Revisão — 0010-retomada-continua

**Revisor:** revisor · **Data:** 2026-12-19 · **Base do diff:** `6943ef1` → árvore de trabalho sem commit (`git diff HEAD` + não rastreados)

Nenhuma regra inegociável quebrada, e o código de produção está correto. Reprovo por dois critérios de aceite com guarda sem teste: as quebras ficam verdes e as sondas mostram efeito real. São os achados 1 e 2.

- **Achado 1:** o mínimo de quatro palavras da busca até W, regra nova desta tarefa (AC5 e AC7). Com três palavras, o texto salta 18 tokens.
- **Achado 2:** o Partial atrasado da sessão anterior depois de Reiniciar (AC11). Três parciais atrasados movem o cursor.

As duas correções são só de teste: o código não muda. Por isso o APK gerado da árvore atual serve para o teste no aparelho; o veredito não pede segurá-lo.

Fora isso, há um defeito anterior à tarefa (OPR-067) e guardas menores sem teste (OPR-068).

## Regras inegociáveis

| Regra | Verificado como | Resultado |
|---|---|---|
| Só `RECORD_AUDIO` no manifesto mesclado | `evidencias/gates.txt` (linhas 92 e 99, debug e release) e leitura dos 4 `AndroidManifest.xml` mesclados em `app/build/intermediates`: só `RECORD_AUDIO`. Nenhuma dependência nova no diff | OK |
| Texto não persiste nem vai para log | `grep -nE 'Log\.\|println\|SavedState\|rememberSaveable\|printStackTrace\|openFileOutput\|Intent'` em `app/src/main` e `core/src/main`: nada. `VoicePrepareFailedOverlay` recebe só `theme` e dois callbacks. `alignState`, `tail`, `finishJob` e `startRequest` ficam em memória. O `println` de `ReproducaoVoskTest` imprime só contagens e nomes de arquivo | OK |
| Áudio não gravado fora de `etapa0/` | Nenhum caminho novo de áudio. Os 30 arquivos de eventos são transcrições dos textos de teste, em `etapa0/eventos/retomada-0010/`, iguais a `evidencias/eventos/` (`diff -r` sem diferença). `unzip -l` do APK: nenhum `retomada-0010` nem `eventos` | OK |
| `align/` sem Android | `grep -rn '^import android' core/src/main`: nada | OK |
| Contratos do TRD inalterados (ou CIA aprovada) | `SpeechEngine`, `SpeechEvent`, `SessionId`, `Token`, `AlignState`, `PrompterUiState` (a `data class`) e `ReadingPhase` sem mudança de assinatura. `ReadingEvent.Start(tokenIndex)` não é contrato do TRD. `voicePrepareFailed` é extensão derivada, sem campo novo. A mudança de semântica do `Aligner` tem CIA com aprovação humana de 2026-12-19 | OK |
| `SessionId` preso ao reconhecedor | `handleSpeechEvent` filtra Partial, Final e Error pelo `event.session` (`PrompterViewModel.kt:258-283`, sem mudança). Reiniciar a partir de `Finished` abre sessão nova (`reiniciarNoFim_abreLeituraNova` confere `SessionId` diferente e Final atrasado descartado). Sonda: 3 Partials atrasados da sessão antiga depois de Reiniciar deixam o cursor em 0 | OK no código; teste incompleto (achado 2, BLOQUEANTE) |
| Cursor nunca abaixo de `highWater − 3` | A busca até W começa em `window.first` = `max(0, cursor − 3, highWater − 3)` (`Aligner.kt:138`). `menorFolga ≥ −3` em 30 leituras e 180 casos alheios × 3 perfis. Quebra R13 (sem piso) fica vermelha | OK |
| Só Compose | `VoicePrepareFailedOverlay` é Compose. `strings.xml` é recurso, não layout. Nenhum `res/layout` | OK |

## Spec e plano

| Critério de aceite | Implementação | Teste |
|---|---|---|
| AC1, AC2 | `Aligner.recover` com duas buscas | `ReproducaoVoskTest.leitura_chegaAoFimSemParadaLonga`. Rodei de novo na cópia: Conservador 29/30 (só `T04-snr8`), parada 123; Normal e Ágil 30/30, parada 98 |
| AC3, AC4 | idem | `falaAlheia_temSaltoLimitado`: 0, 14 e 18 de 180 acima de 5, maior 4, 27 e 27, menor 0, 0 e −3. Números iguais ao piso; o teste trava o piso com `<=` |
| AC5 | Busca até `cursor + W` | `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem`, `retomadaConsideraCandidatosAteW` (C1/C2 vermelhas, pela prova do plano) |
| AC6 | Busca perto com *k* palavras e uma não comum | `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte` |
| AC7 | `singleOrNull`, duas não comuns, sem palavra isolada | `aposFalhaSequenciaRepetidaAteWMantemOCursor`, `aposFalhaPalavrasComunsNaoRetomamAteW`, `aposFalhaUmaPalavraIsoladaNaoMoveOCursor`. **O mínimo de quatro palavras não tem teste** (achado 1, R9) |
| AC8 | Três testes da lista e dois fora dela, justificados no plano e na CIA | Diffs conferidos: só mudam a expectativa da regra revogada. Nenhum teste apagado sem substituto |
| AC9 | `startReading`: no último token, `startFrom(0)` | `iniciarDepoisDoFim_comecaDoInicio`, `iniciarComOCursorNoUltimoToken_semTerPassadoPorFinished_comecaDoInicio` |
| AC10 | `rebuildAligner` não zera `alignState`; `Start` leva `ResetPosition(cursor)` | `leituraInterrompida_voltaAMesmaPalavra_mesmoComAjusteNoMeio`, `ajusteDuranteALeitura_naoPerdeOPonto` |
| AC11 | `restartReading` em `Finished` chama `startFrom(0)`; `dispatch` zera `elapsedMs` e `warning` | `reiniciarNoFim_abreLeituraNova`, `reiniciarNaPausa_naoZeraOCronometro`. **Só o Final atrasado é testado; o Partial atrasado não** (achado 2, R3) |
| AC12 | `voicePrepareFailed` derivado; overlay; `startInConstantMode` | As três `falhaAoPreparar_*`, `falhaDeCapturaNaoMostraFalhaDePreparo`, `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` |
| AC13 | `strings.xml` com as 3 strings; overlay sem texto dinâmico | Leitura do arquivo. Visual: pendente de aparelho |
| AC14 | — | `evidencias/gates.txt`: `BUILD SUCCESSFUL`. Na cópia: 185 verdes = 133 `:core` + 50 `:app` + 2 sondas minhas, que existem só na cópia |
| AC15 | `manageFinish` no fim de `dispatch` e de `advanceCursor` | As seis `fim_*` (V7 a V10 vermelhas, pela prova do plano) |

Desvios do plano: justificados.

- **A Parte B pulou o vermelho.** O vermelho esperado era só de compilação, e as quebras V1 a V17 do arquiteto (`quebras-app.txt`) ficaram vermelhas. Aceito.
- **`setText` também zera `reconciler` e `tail`.** É inofensivo: depois de `setText` não há sessão ativa útil, e o próximo `Start` zera os dois de novo.
- **Sem prévias do Compose.** A dependência `ui-tooling-preview` não existe no projeto, e o plano veta dependência nova. Aceito.

Escopo da aprovação humana conferido no diff de `docs/`. O PRD muda só na regra de retomada, na tabela (W) e no Fluxo de encerramento. O TRD muda na regra de retomada, nas regras de Iniciar, Finished, Espera no fim, Falha ao preparar e Cronômetro, e na linha "Reiniciar". Em "Encerrar" entrou `endSession`, que só documenta o que a máquina já fazia. Nada fora do aprovado.

### Corridas verificadas (pedido do orquestrador)

- **`startRequest`, `prepare()` e `endReading`.** Toda chamada de `startFrom` incrementa o contador, e `endReading` também. A corrotina só despacha `Start` se ninguém mais pediu. Dois Iniciar seguidos durante o preparo: só o último despacha. Sair durante o preparo: nenhum despacha (quebra R8 vermelha). O `prepare()` não é cancelado, então o `VoskEngine` não fica preso em `Preparing`. Tudo roda na thread principal (`viewModelScope`), sem corrida de memória.
- **`manageFinish` em todas as transições.** Ele é chamado no fim de `dispatch` (Pause, End, Reposition, Background, Finish, Start, ModeChanged) e de `advanceCursor`, e o evento de erro passa por `dispatch(Pause)`. A condição lê `_uiState` depois dos efeitos colaterais. Quando a captura falha, `BeginSession` grava `Paused` antes, e a contagem não começa. O `delay` cancelado antes de retomar não chega a chamar `finishReading()`.
- **`voicePrepareFailed`.** Não aparece num preparo normal, porque `prepare()` grava `Preparing` antes de suspender e o coletor publica `micAvailable = true`. Também não aparece ao abrir a tela, porque o coletor de estado roda no `init` em `Main.immediate` com `Idle` e publica `true`. Pode aparecer por um quadro quando uma falha anterior já deixou `micAvailable = false` e a tela abre antes da recomposição. Isso é cosmético e não entra como achado. Sonda: com o motor falhando desde a abertura, o painel aparece já no Editor (Idle, Voice, `micAvailable = false`). O Editor não lê a derivação, então não há efeito visível.
- **Troca de ajuste.** `rebuildAligner` mantém `alignState`. `ajusteDuranteALeitura_naoPerdeOPonto` pega a volta do zeramento (V3). Nenhum teste confere que o **novo** perfil passa a valer (R6 verde, achado 3).
- **Sessão ao reiniciar.** Em `Finished` os efeitos são `ResetPosition`, `StartCapture` e `BeginSession`, com `SessionId` novo. Na pausa: `Reposition` mais `Resume`, que abre `BeginSession` também com id novo.

## Testes (Q2 e Q3)

Fiz as quebras numa cópia em `scratchpad/revisao`, com um Gradle `--offline`, `:core:test` e `:app:testDebugUnitTest`. Antes de cada rodada apaguei os XML de resultado. O arquivo foi restaurado num `finally`, e a árvore principal ficou intocada (`cmp` de todos os arquivos do diff contra a cópia: iguais).

| Quebra | Resultado |
|---|---|
| BASE (sem quebra) | 185 verdes (183 da suíte + 2 sondas) |
| R4 `Final` de sessão antiga aceito | Vermelho: `reiniciarNoFim_abreLeituraNova` e 2 antigos |
| R8 `endReading` não invalida o pedido | Vermelho: `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` |
| R11 busca até W sem limite curto na última palavra | Vermelho: `recuperacao_palavraNovaIgualAoLimiarCurtoPassa` |
| R13 janela sem o piso `highWater − 3` | Vermelho: `recuosSucessivosNaoPassamDeHighWaterMenos3` |
| R3 `Partial` de sessão antiga aceito | **Verde** (achado 2, BLOQUEANTE). Sonda: com 3 parciais atrasados, o cursor vai de 0 a 3 |
| R5 `Error` de sessão antiga aceito | **Verde** (achado 3) |
| R9 busca até W com 3 palavras (sem `heard.size >= RECOVERY_WORDS`) | **Verde** (achado 1, BLOQUEANTE). Sonda: T01, cursor perdido em 10, três palavras terminando em 28: o cursor salta para 28 nos três perfis. Com o código atual, fica em 10 |
| R6 ajuste não recria o `Aligner` | **Verde** (achado 3) |
| R1 `manageFinish` sem conferir modo Voz | **Verde** (achado 3) |
| R7 painel sem conferir modo | Verde. Hoje a combinação Idle + Constante + `micAvailable = false` não aparece na tela de leitura |
| R2 reabrir não zera `warning` | Verde. Quebra equivalente na prática: o próximo tique de 100 ms recalcula o aviso |
| R10 perto ambíguo bloqueia a busca até W | Verde. Mudança de política, não de invariante; fica no OPR-068 |
| R12 busca até W começa no cursor | Verde. Equivalente na prática: o trecho para trás já é coberto pela busca perto |

Contagem mínima (Q3): AC1 a AC3 usam 30 leituras e 180 casos alheios por perfil, contados no teste (`assertEquals(180, casos.size)`). `entrada_temOsTrintaArquivos` exige mais de 100 eventos por arquivo. AC15 é medido com tempo virtual e bordas de 1.999 e 2.000 ms.

## Achados

| # | Severidade | Arquivo:linha | Achado | Evidência | O que resolve |
|---|---|---|---|---|---|
| 1 | BLOQUEANTE | `Aligner.kt:137`; testes em `AlignerRetomadaTest` | A guarda `heard.size >= RECOVERY_WORDS` da busca até W é nova nesta tarefa e é a regra "quatro palavras" aprovada no PRD e no TRD (AC5, AC7). Nenhum teste fica vermelho sem ela. A mesma cláusula já tinha ficado sem teste na 0002 | Quebra R9 verde, 183/183. Sonda: T01, cursor perdido em 10, três palavras distintivas terminando em 28: o cursor vai a 28 nos três perfis do app. Com o código atual, fica em 10 | Teste em `AlignerRetomadaTest`, nos três `PerfisDoApp`: depois de uma falha, três palavras exatas, únicas e com duas ou mais não comuns, terminando a mais de 5 tokens e dentro de W, deixam o cursor parado; a quarta palavra retoma. Confirmar que R9 fica vermelha |
| 2 | BLOQUEANTE | `PrompterViewModel.kt:259`; teste `reiniciarNoFim_abreLeituraNova` | O AC11 diz "um evento atrasado da sessão anterior não move o cursor", e o teste só manda `Final`. Tirar o filtro de sessão do `Partial` fica verde. O primeiro parcial só prepara o reconciliador, então o teste precisa de dois ou mais. Mesmo ponto cego da 0001 e da 0003 (regra 7) | Quebra R3 verde. Sonda: 3 parciais atrasados da sessão antiga depois de Reiniciar levam o cursor de 0 a 3 com a quebra; com o código atual fica em 0 | Em `PrompterInicioEFimTest`, depois de Reiniciar, mandar 2 ou mais `antigo.partial(...)` crescentes e conferir cursor 0. Confirmar que R3 fica vermelha |
| 3 | IMPORTANTE | `PrompterViewModel.kt:277`, `:51`, `:306-312` | Guardas corretas sem teste: `Error` de sessão antiga (R5), perfil novo depois de trocar o ajuste (R6, o `rebuildAligner()` do coletor é desta tarefa) e o `manageFinish` só no modo Voz (R1, novo) | R5, R6 e R1 verdes | OPR-068. Pode entrar junto com a correção dos achados 1 e 2 |
| 4 | IMPORTANTE (anterior à tarefa, não bloqueia) | `ReadingStateMachine.kt:160-176` | Voz → Constante na pausa não emite `stopCapture`, e Encerrar em Constante também não. O microfone fica aberto no Editor (contra o TRD §Troca de modo na pausa). Depois disso, Iniciar no modo Voz não faz nada: o motor está em `Capturing`, e `startFrom` só trata Idle, Failed, Preparing e Ready. A leitura fica em Idle, sem painel e sem mensagem. Constante → Voz na pausa também não faz `startCapture`; com o motor em Failed, Retomar fica em Paused sem explicação. Só acontece se a pessoa trocou para Constante numa pausa; o caminho normal (Editor, Iniciar em Voz) não passa por aqui | Sonda na cópia: `pausa->constante motor=Capturing`, `saiu motor=Capturing fase=Idle`, `iniciar de novo em Voz motor=Capturing fase=Idle` (duas tentativas). Igual em `6943ef1` (máquina sem mudança nesse trecho) | OPR-067, tarefa própria |
| 5 | MENOR | `ReproducaoVoskTest.kt:10` | O KDoc cita `PrompterViewModelTest.parametrosDoAppSaoOsDaReproducao`, mas o teste está em `PrompterInicioEFimTest` | Leitura | Corrigir junto com o achado 1 |
| 6 | MENOR | `PrompterScreen.kt:353-370` | Na pausa com captura falha (Paused, `micAvailable = false`), a tela mostra só o `PauseOverlay`, sem dizer por que Retomar não abre o microfone | Leitura | Coberto pelo OPR-067 |

Rodada 2: ver a seção "Rodada 2" no fim. Os achados 1 e 2 estão resolvidos.

OPR-060 e OPR-062 fecham nesta revisão. A frase deixa de limitar a retomada, e a espera de 2 s foi implementada e testada.

## Não verificado

- Aparelho: voz humana, ruído, L30, latência no Ágil, a tela de falha com 48 dp e as transições Fim, Reiniciar e Voltar ao Editor pela tela. Tudo fica pendente para o `qa-publicacao`, como o spec manda.
- Não rodei de novo `lint`, `verifyMergedManifest` nem `assembleDebug`. Li o `gates.txt`, os manifestos mesclados e o APK: `app-debug.apk` de 15:49:26, mais novo que todo arquivo de `app/src` e `core/src`, com `final.mdl` de 13549849 bytes e `Gr.fst` de 16007119.
- Compose UI Test do overlay: não existe, e o spec não exige.

## Rodada 2 (2026-12-19)

**Veredito: APROVADO.** Os dois bloqueantes viraram teste, e as quebras ficam vermelhas. Nenhum arquivo de produção mudou desde a rodada 1.

Escopo da rodada: `registro-fix-core.md`, `registro-fix-app.md`, `evidencias/gates-2.txt` e as quebras refeitas por mim. O resto da rodada 1 vale como está.

### Produção inalterada

- `diff -rq` de `app/src/main` e `core/src/main` contra a cópia da rodada 1 (`scratchpad/revisao`): iguais. Diferem só `AlignerRetomadaTest.kt`, `ReproducaoVoskTest.kt` (KDoc) e `PrompterInicioEFimTest.kt`, além das sondas que existiam só na cópia.
- Nenhum arquivo de `app/src/main`, `core/src/main` ou dos `build.gradle.kts` é mais novo que o APK.
- `sha256sum app/build/outputs/apk/debug/app-debug.apk`: `6e659105ed7c86a8ca0c8119091a38c5c20634712fdf7e2254bde8b8675c5017` (15:49), o mesmo do `test_result.md`. O APK testado pelo QA é o desta árvore.
- `gates-2.txt`: `verifyDebugMergedManifest` e `verifyReleaseMergedManifest` só com `RECORD_AUDIO`, `ktlintCheck`, `lint` e testes `BUILD SUCCESSFUL`. Não rodei os gates de novo; não há mudança de produção nem de dependência.

### Quebras (cópia `scratchpad/revisao2`)

Cópia nova por `tar` da árvore principal, sem `.git`, `.tools`, `build` e `local.properties`. Ambiente do impl_plan (`JAVA_HOME`, `ANDROID_HOME` e `GRADLE_USER_HOME` de `.tools`), `gradlew.bat --offline`, um Gradle por vez. Script `scratchpad/q2r2.py`: apaga `test-results` antes, lê os XML, restaura num `finally`. Depois: `diff -rq` de `app/src` e `core/src` entre a cópia e a árvore principal, sem diferença.

| Quebra | Resultado |
|---|---|
| BASE | `:core` 134/134, `:app` 54/54 verdes |
| C1: sem `heard.size >= RECOVERY_WORDS &&` (`Aligner.kt:137`) | **Vermelho**: `aposFalhaTresPalavrasExatasAteWNaoRetomamEQuartaRetoma` |
| C2: `heard.size > RECOVERY_WORDS` | Vermelho: 12 testes, entre eles o novo e `puloDentroDeWT01_retomaNaQuartaPalavra` |
| C3: `heard.size >= RECOVERY_WORDS - 1` | **Vermelho**: `aposFalhaTresPalavrasExatasAteWNaoRetomamEQuartaRetoma` |
| A1: `Partial` sem filtro de sessão (`PrompterViewModel.kt:259`) | **Vermelho**: `reiniciarNoFim_parciaisAtrasadosDaSessaoAntigaNaoMovemOCursor` |
| A2: `Partial` só exige uma sessão ativa (`activeSessionId == null`) | Vermelho: o mesmo teste |
| A3: `Error` aceita qualquer sessão (`:277`) | Vermelho: `reiniciarNoFim_erroDaSessaoAntigaNaoPausaALeitura` |
| A4: ajuste sem `rebuildAligner()` (`:51`) | Vermelho: `trocarSensibilidadeComALeituraEmCurso_valeParaAProximaFala` |
| A5: `manageFinish` sem `state.mode == ScrollMode.Voice` | Vermelho: `fim_naoEncerraNoModoConstante` |

Leitura dos testes novos (Q3):

- O teste do `:core` roda nos três perfis do app. As três palavras e a quarta vêm da mesma fala, que termina a 10 tokens do cursor e dentro de W. Ele confere `cursor`, `highWater` e `Move`.
- O teste do `:app` manda quatro parciais crescentes da sessão antiga, o que passa do primeiro parcial, que só prepara o reconciliador. Depois confere que a sessão nova ainda anda.

### Situação dos achados

| # | Situação |
|---|---|
| 1 | Resolvido (C1 e C3 vermelhas) |
| 2 | Resolvido (A1 e A2 vermelhas) |
| 3 | Resolvido nesta tarefa (A3, A4 e A5 vermelhas). No OPR-068 sobra só o item (d), a busca perto ambígua que bloqueia a busca até W |
| 4 | Segue no OPR-067, tarefa própria; não bloqueia |
| 5 | Resolvido (KDoc cita `PrompterInicioEFimTest`) |
| 6 | Segue coberto pelo OPR-067 |

Não mexi no registro. O orquestrador decide se atualiza o texto do OPR-068 para (d).

### Ainda não verificado

Tudo que depende de aparelho, como na rodada 1. O QA cuida disso.
