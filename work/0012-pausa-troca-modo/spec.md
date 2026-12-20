# Spec — 0012-pausa-troca-modo

**Autor:** analista · **Data:** 2026-12-19 · **Aprovação:** automática, pendente de conferência

Decisões e alternativas: `brainstorm.md` (D1–D11). Origem: OPR-067 e `work/0010-retomada-continua/code_review.md`, achados 4 e 6.

## O que e por quê

Trocar de Voz para Constante na pausa deixa o microfone aberto. Encerrar no modo Constante também não fecha. O microfone continua aberto no Editor, e depois Iniciar no modo Voz não faz nada: a leitura fica em Idle, sem mensagem. Na volta para Voz na pausa, a captura não abre, e com o motor em Failed Retomar fica em Paused sem explicação.

Esta tarefa alinha a troca de modo na pausa e o Encerrar ao TRD. O microfone só fica aberto em Reading ou Paused no modo Voz. Quando o microfone não está disponível na pausa, a tela diz isso e oferece saída.

## Requisitos atendidos

- PRD: R2 (modo Constante sem microfone); §Estados adicionais ("Leitura no modo Constante [...] sem microfone"; erro de voz com "Tentar de novo" e "Usar só o modo Constante"); §Fluxo de encerramento (Encerrar volta ao Editor com o texto).
- TRD §Máquina de estados da leitura: regras transversais **Troca de modo na pausa**, **Encerrar**, **Modo Constante**, **Sessão ativa**, **Microfone na pausa** e a linha "Erro do motor" da tabela.
- TRD §Contratos, regras do `SpeechEngine` (sessão, `startCapture`/`stopCapture`).
- AGENTS.md, regras inegociáveis 3 (nenhum áudio gravado), 5 (contratos fixos), 6 (cursor) e 7 (sessão sagrada).

Nenhum contrato do TRD muda. `ReadingEvent`, `SideEffect` e `TransitionResult` não são contratos (0010, `code_review.md` linha 24). A explicação na tela usa uma extensão derivada de `PrompterUiState`, sem campo novo (D5).

## Critérios de aceite

Todos os testes são de unidade na JVM (`./gradlew testDebugUnitTest`), com `FakeSpeechEngine`. Quando o fake não reproduz um estado, o teste usa um `SpeechEngine` local, como `PrompterInicioEFimTest.kt:47`. Isso vale para um motor parado em `Preparing`, um `startCapture` que falha e um `prepare()` que falha e depois passa. "Motor fechado" quer dizer `engine.state` fora de `Capturing` e `Recognizing`.

**Máquina de estados (`ReadingStateMachineTest`)**

- [ ] **AC1.** `transition(Paused, Voice, ModeChanged(Constant))` devolve fase `Paused`, modo `Constant` e, entre os efeitos, `StopCapture`. Nenhum `BeginSession` nem `StartCapture`.
- [ ] **AC2.** Troca Constante → Voz em Paused, com o cursor c fornecido pelo ViewModel.
  - O resultado é fase `Paused` e modo `Voice`.
  - Os efeitos são, nesta ordem, `ResetPosition(c)` e depois `StartCapture`. Nenhum `BeginSession`.
  - `transition` hoje não recebe o cursor. Um jeito é o evento levar o índice, como em `ModeChanged(Voice, tokenIndex = c)`. `ReadingEvent` não é contrato do TRD, e o mecanismo fica com o arquiteto.
  - O teste confere o índice `c` no `ResetPosition`.
- [ ] **AC3.** `ModeChanged` para o modo atual (Voz → Voz, Constante → Constante) em Paused ou Idle não emite efeito.
- [ ] **AC3b. Troca no Editor não toca o microfone.** Os chips de modo do Editor chamam `changeMode` com a fase em `Idle`.
  - `transition(Idle, Constant, ModeChanged(Voice))` troca o modo e não emite efeito: nenhum `StartCapture` e nenhum `ResetPosition`.
  - `transition(Idle, Voice, ModeChanged(Constant))` troca o modo e não emite efeito.
  - Em `Finished`, `ModeChanged` continua sem efeito e sem troca, como hoje.
  - No ViewModel, com o motor Ready, em `Idle`: trocar Voz → Constante → Voz. O motor continua `Ready` depois de cada troca.
- [ ] **AC4.** `End` emite `EndSession` e `StopCapture` e leva a `Idle` nos dois modos, a partir de Reading, Paused e Finished.

**ViewModel com `FakeSpeechEngine` (`PrompterViewModel`)**

- [ ] **AC5. Sonda do revisor, regressão.** Texto de `etapa0/textos/`, motor Ready, modo Voz. Sequência: Iniciar, Pausar, trocar para Constante, Encerrar.
  - Depois da troca para Constante: motor em `Ready`, fase `Paused`, cursor igual ao de antes da troca.
  - Depois de Encerrar: motor em `Ready`, fase `Idle`.
  - Depois: trocar para Voz e Iniciar. Fase `Reading`, motor `Recognizing`, e o `SessionId` ativo é diferente de todos os anteriores.
  - Com o código atual, este teste fica vermelho; a sonda registrou `iniciar de novo em Voz motor=Capturing fase=Idle`.
- [ ] **AC6. Invariante de microfone.** Partindo de motor Ready, rodar cada sequência abaixo e conferir o estado depois de cada ação:
  - Iniciar (Voz), Pausar, Constante, Retomar, Pausar, Encerrar.
  - Iniciar (Constante), Pausar, Voz, Constante, Encerrar.
  - Iniciar (Voz), Pausar, Constante, Voz, Retomar, Encerrar.

  O resultado observável:
  - Com o modo Constante, o motor está fechado.
  - Com a fase em `Idle`, o motor está fechado.
  - `startCapture` nunca é chamado com o motor fora de `Ready`: nenhuma `IllegalStateException` do fake.
- [ ] **AC7. Constante → Voz com motor Ready.** Iniciar em Constante, Pausar, trocar para Voz.
  - Motor em `Capturing`, fase `Paused`, nenhum reconhecedor novo em `engine.recognizers`.
  - Retomar leva a `Reading`, com exatamente um reconhecedor novo e o motor em `Recognizing`.
- [ ] **AC8. Sessão antiga depois da volta para Voz.** Iniciar em Voz e guardar o reconhecedor (sessão A). Pausar, trocar para Constante, trocar para Voz e Retomar (sessão B).
  - Mandar 3 `Partial` crescentes e 1 `Final` pelo reconhecedor da sessão A, com palavras que casariam logo depois do cursor: o cursor não muda.
  - São 2 ou mais parciais porque o primeiro só prepara o reconciliador.
  - Depois, fala da sessão B que casa logo depois do cursor move o cursor para a frente.
- [ ] **AC9. Posição preservada na ida e volta (R3 na pausa).** Iniciar em Voz, deixar a fala levar o cursor a P ≥ 10, Pausar, trocar para Constante e depois para Voz.
  - `uiState.cursor` continua P depois de cada troca.
  - Depois de Retomar, uma fala da sessão nova com as palavras logo depois de P move o cursor para depois de P.
  - O reposition do AC2 não é observável pelo ViewModel enquanto o modo Constante não mover o cursor (OPR-072). Por isso a ordem e a presença dele são verificadas no AC2, na máquina de estados.
- [ ] **AC10. Constante → Voz com motor em Failed.** Motor que falha no `prepare()` do `init`. Iniciar em Constante, Pausar, trocar para Voz.
  - `startCapture` não é chamado.
  - Fase `Paused`, modo `Voice`, `micAvailable == false`.
  - A extensão derivada de aviso do microfone na pausa é verdadeira.
  - Retomar mantém `Paused` e o aviso verdadeiro, sem exceção.
- [ ] **AC11. Constante → Voz com motor em Preparing.** Motor local parado em `Preparing`. Iniciar em Constante, Pausar, trocar para Voz.
  - `startCapture` não é chamado, e a fase fica `Paused`.
  - Depois que o motor chega a `Ready`, Retomar leva a `Reading` com sessão ativa nova.
- [ ] **AC12. Aviso derivado.** A extensão nova é verdadeira só quando a fase é `Paused`, o modo é `Voice` e `micAvailable` é falso.
  - Teste de tabela: falsa em `Paused` com modo `Constant`; falsa em `Paused`, `Voice`, `micAvailable` verdadeiro; falsa em `Idle`, `Reading` e `Finished`.
  - `voicePrepareFailed` não muda de significado: os testes da 0010 continuam verdes sem edição.
- [ ] **AC13. "Tentar de novo" na pausa.** Motor local que falha no primeiro `prepare()` e passa no segundo. Estado: Paused, modo Voz, aviso verdadeiro (como no AC10).
  - Contando a partir do toque, "Tentar de novo" chama `prepare()` exatamente uma vez a mais. O `init` do ViewModel já chamou o primeiro.
  - Ao fim, motor em `Capturing`, fase `Paused`, aviso falso. Nenhuma sessão aberta antes de Retomar.
  - Retomar leva a `Reading` com sessão nova.
  - Se o segundo `prepare()` também falhar, a fase fica `Paused` e o aviso verdadeiro.
- [ ] **AC14. Desistência durante o preparo.** Motor local cujo `prepare()` só termina quando o teste libera. Em Paused, modo Voz e aviso verdadeiro, tocar "Tentar de novo" e, antes de liberar o preparo, fazer cada uma destas ações, num caso de teste cada:
  - Encerrar;
  - trocar para Constante;
  - `onActivityStop(isChangingConfigurations = false)`.

  Liberar o preparo com sucesso. O resultado: `startCapture` não é chamado, e o motor fica `Ready`.
- [ ] **AC15. "Usar só o modo Constante" na pausa.** Com o aviso verdadeiro, a ação leva a modo `Constant`, fase `Paused`, motor fechado e aviso falso.
- [ ] **AC16. Iniciar em Voz nunca termina em Idle calado.** Para cada estado inicial do motor (`Ready`, `Idle`, `Failed` que se recupera no `prepare()`, `Failed` que não se recupera) e para o motor deixado como a sequência do AC5 o deixava antes da correção:
  - depois de Iniciar no modo Voz e de o preparo terminar, vale exatamente uma destas situações:
    - (a) `Reading` com sessão ativa nova;
    - (b) `Idle` com `voicePrepareFailed` verdadeiro;
    - (c) `Paused` com o aviso do AC12 verdadeiro.
  - O mecanismo fica com o arquiteto (D9).

**Tela e gates**

- [ ] **AC17.** Em Paused, modo Voz e `micAvailable` falso, a tela de leitura mostra um aviso com as ações "Tentar de novo" e "Usar só o modo Constante".
  - Os textos ficam em `strings.xml`, em pt-BR. A mensagem é genérica e não diz a causa.
  - Alvos de toque têm 48 dp ou mais.
  - Verificação: um teste de Compose UI (`connectedDebugAndroidTest`) ou uma captura de tela do QA no aparelho, anexada à pasta.
- [ ] **AC18.** Ficam verdes: `./gradlew testDebugUnitTest lint ktlintCheck verifyMergedManifest`. O manifesto mesclado continua só com `RECORD_AUDIO`. Nenhum teste existente fica desativado ou editado para passar, exceto os que fixavam o comportamento antigo de `End`/`ModeChanged` sem captura. Esses ficam listados no `impl_plan.md`.
- [ ] **AC19. Q2.** Cada quebra abaixo deixa vermelho pelo menos um teste novo:
  - tirar o `StopCapture` de `ModeChanged(Constant)`;
  - tirar o `StopCapture` de `End` no modo Constante;
  - inverter a ordem `ResetPosition`/`StartCapture` em `ModeChanged(Voice)`;
  - tirar a guarda de `Ready` antes de `startCapture` na troca para Voz;
  - fazer `ModeChanged(Voice)` emitir `StartCapture` também em `Idle`;
  - tirar o filtro de sessão do `Partial`.

## Fora do escopo

- Alinhador (`align/`), parâmetros e OPR-068 (d).
- Tela de fim e tempo total (OPR-066).
- Guardas do OPR-068.
- Troca de modo durante Reading (PRD R3 em leitura). A máquina continua ignorando (D11).
- A rolagem do modo Constante atualizar o cursor do ViewModel (TRD §Rolagem). Registrado como OPR-072. Por isso, no aparelho, o reposition do AC2 usa o cursor de quando a leitura entrou no modo Constante.
- `startCapture` na volta do segundo plano em Paused (TRD, tabela). Registrado como OPR-071.
- Diálogo "Encerrar leitura?" no Voltar em Paused (OPR-073).
- Aviso para erro de sessão (`Error` com `SessionId`, `micAvailable` verdadeiro) e o coletor de estado que sobrescreve `micAvailable` (OPR-074).
- Contagem regressiva (Countdown), que o app não usa hoje.
- Mostrar a causa da falha do microfone, que exige um campo novo em `PrompterUiState` e uma CIA.

## Mudança proposta no PRD (se houver)

Nenhuma.

## Perguntas em aberto

- Nenhuma.
