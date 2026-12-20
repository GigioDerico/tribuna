# Brainstorm — 0012-pausa-troca-modo

**Autor:** analista · **Data:** 2026-12-19 · Origem: OPR-067 (`registers/opr_register.md`) e `work/0010-retomada-continua/code_review.md`, achados 4 e 6.

## Intenção

O orador troca de modo na pausa (Voz ⇄ Constante) e encerra a leitura sem deixar o microfone aberto. Depois disso, Iniciar e Retomar no modo Voz funcionam ou dizem por que não funcionam. Hoje, três defeitos quebram isso:

1. **Voz → Constante na pausa.** `ModeChanged` não emite `StopCapture`, e `End` no modo Constante também não. O microfone fica aberto no Editor, contra o TRD §Troca de modo na pausa e §Encerrar.
2. **Iniciar depois disso.** O motor fica em `Capturing`. `startFrom` só trata Idle, Failed, Preparing e Ready, então não despacha `Start`. A leitura fica em Idle, sem painel e sem mensagem.
3. **Constante → Voz na pausa.** Não há `startCapture` nem reposition. Com o motor em Failed, Retomar fica em Paused sem explicação.

## Como funciona hoje (leitura do código)

- `ReadingStateMachine.transition` (`viewmodel/ReadingStateMachine.kt`):
  - `ModeChanged` em Paused ou Idle só troca o modo, sem efeito. Em outras fases, ignora.
  - `End` emite `EndSession` e `StopCapture` só no modo Voz.
- `PrompterViewModel.executeSideEffects`:
  - `StopCapture` só chama o motor se ele estiver em `Capturing` ou `Recognizing`.
  - `StartCapture` chama `startCapture()` sem guarda. Se falhar, põe a leitura em Paused e faz `return`, o que pula os efeitos seguintes da lista.
  - `BeginSession` abre a captura se o motor estiver em Ready. Se não chegar a `Capturing`, fica em Paused com `micAvailable = false`.
- `VoskEngine.startCapture` e `FakeSpeechEngine.startCapture` fazem `check(state == Ready)`. Chamar fora de Ready lança `IllegalStateException`, ou seja, o app fecha.
- `PrompterUiState.voicePrepareFailed` é uma extensão derivada (spec 0010, AC12): Idle, modo Voz e `!micAvailable`. Em Paused, a tela mostra só o `PauseOverlay` (achado 6 da 0010).
- `ReadingEvent`, `SideEffect` e `TransitionResult` não são contratos do TRD (0010, `code_review.md` linha 24). `PrompterUiState`, a data class, é contrato.

## Decisões

| # | Pergunta | Alternativas | Escolha | Porquê |
|---|---|---|---|---|
| D1 | Onde ficam as regras de captura da troca de modo e do Encerrar? | (a) Na `ReadingStateMachine`, como efeitos. (b) Só no ViewModel, contornando a máquina | (a) | O TRD §Máquina de estados manda as transições e os efeitos de voz para a função pura testada sem interface. O ViewModel continua com as guardas de estado do motor |
| D2 | Encerrar no modo Constante emite `EndSession` e `StopCapture`? | (a) Sim, nos dois modos. (b) Só no modo Voz, como hoje | (a) | O TRD §Encerrar diz "endSession; stopCapture" sem condição de modo. O ViewModel já ignora `StopCapture` com o motor fora de `Capturing`/`Recognizing`, então no caminho normal do modo Constante nada acontece. Isso fecha também capturas órfãs vindas de outro caminho |
| D3 | Constante → Voz na pausa com o motor fora de Ready (Idle, Preparing, Failed)? | (a) Chamar `startCapture` mesmo assim. (b) Não chamar, ficar em Paused e expor o estado. (c) Voltar a leitura a Idle | (b) | (a) fecha o app pelo `check(Ready)`. (c) perde a pausa e contraria o TRD ("a sessão abre ao retomar"). Com o motor em Failed, `micAvailable` fica falso e a tela explica |
| D4 | Ordem dos efeitos em Constante → Voz | (a) Reposition, depois `StartCapture`. (b) `StartCapture`, depois reposition | (a) | Com (b), uma falha de captura faz `return` e pula o reposition. O TRD §Iniciar já fixa reposition antes do `startCapture` |
| D5 | Como a tela explica o microfone indisponível na pausa, sem mudar `PrompterUiState`? | (a) Campo novo com o motivo (contrato, CIA e portão humano). (b) Extensão derivada: Paused, modo Voz e `!micAvailable`, com texto genérico | (b) | Mesma solução do `voicePrepareFailed` (0010). A CIA da 0010 já registrou que dizer o motivo exigiria um campo novo. A mensagem genérica basta para o orador decidir |
| D6 | Que opções o aviso da pausa oferece? | (a) Só texto; Retomar tenta de novo. (b) "Tentar de novo" e "Usar só o modo Constante", como no PRD (estados adicionais, tela de erro de voz) | (b) | O PRD já define essas duas opções para o erro de voz, e o TRD §Erro do motor manda oferecer o modo Constante. Repetir o padrão evita uma tela nova |
| D7 | O que "Tentar de novo" faz na pausa? | (a) `prepare()` se preciso, `startCapture` se Ready, e continua Paused. (b) Igual a (a), mas já retoma (Reading) | (a) | O TRD §Troca de modo na pausa diz que a sessão abre ao retomar. Retomar continua sendo um toque do orador; nada ouvido antes influencia o cursor |
| D8 | Desistência durante o preparo de "Tentar de novo" | (a) Abre o microfone mesmo assim ao fim do preparo. (b) Desiste se o orador encerrou, trocou para Constante ou foi ao segundo plano no meio | (b) | O TRD §Falha ao preparar o motor diz: "Sair da tela durante o preparo desiste do início". Vale o mesmo cuidado do OPR-027 |
| D9 | `startFrom` deve tolerar um motor em `Capturing`/`Recognizing` com a fase em Idle? | (a) Exigir no spec. (b) Fixar só o resultado observável e deixar o mecanismo ao arquiteto | (b) | Corrigido D1 e D2, esse estado não deveria existir. O spec exige que Iniciar em Voz nunca termine em Idle calado. Se a defesa fica no `startFrom` ou não, decide o arquiteto |
| D10 | Troca para o mesmo modo (Voz → Voz na pausa) | (a) Repetir os efeitos. (b) Nenhum efeito | (b) | Repetir `startCapture` com o motor em `Capturing` fecha o app |
| D11 | Troca de modo durante Reading (PRD R3) entra? | (a) Sim. (b) Não; a máquina continua ignorando | (b) | O pedido é sobre a pausa. A tela só oferece a troca no `PauseOverlay`. R3 em Reading pede desenho próprio (rolagem conduz o cursor) |

## Limitação conhecida

No modo Constante, a rolagem não atualiza o cursor do ViewModel: `PrompterScreen` só chama `dispatchRawDelta`. Por isso, o "reposition no cursor atual" de Constante → Voz usa o cursor do ViewModel, que no aparelho fica onde a leitura estava ao entrar no modo Constante. Os testes conferem contra `uiState.cursor`, e isso está certo. O QA não deve ler um teste verde como posição certa no aparelho. Esse ponto vai para o registro (OPR-072), fora desta tarefa. Também registrados: OPR-071 (volta do segundo plano sem `startCapture`), OPR-073 (Voltar em Paused sem diálogo) e OPR-074 (erro de sessão sem aviso; `micAvailable` sobrescrito pelo coletor).

## Portão humano

Nenhum. Não muda contrato do TRD, chave do DataStore, manifesto nem requisito do PRD. A explicação usa extensão derivada (D5).
