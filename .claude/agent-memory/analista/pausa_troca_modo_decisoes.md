---
name: pausa-troca-modo-decisoes
description: Decisões de escopo da 0012 (microfone na troca de modo na pausa e no Encerrar): invariantes de captura, aviso derivado, Tentar de novo na pausa
metadata:
  type: project
---

Decisões da 0012-pausa-troca-modo (2026-12-19), que valem para tarefas futuras:

- Invariante de microfone: modo Constante ou fase Idle => motor fora de Capturing/Recognizing. `startCapture` só com o motor em Ready, porque VoskEngine e o fake fazem `check(Ready)` e o app fecharia.
- Encerrar emite endSession + stopCapture nos dois modos (TRD §Encerrar não tem condição de modo). O ViewModel ignora o stopCapture se a captura não estiver aberta.
- Constante -> Voz na pausa: ResetPosition antes de StartCapture. O `return` do StartCapture que falha pula os efeitos seguintes. A sessão só abre ao Retomar.
- Explicação na tela sem mudar `PrompterUiState`: extensão derivada (como `voicePrepareFailed`), com mensagem genérica. Mostrar a causa exige campo novo, CIA e portão humano.
- "Tentar de novo" na pausa: prepare() + startCapture e continua Paused. Desiste se o orador encerrar, trocar de modo ou for ao segundo plano no meio.
- `ReadingEvent`/`SideEffect`/`TransitionResult` não são contratos do TRD; mexer neles não pede CIA.

**Why:** OPR-067; o TRD §Troca de modo na pausa e o §Encerrar já decidem o comportamento, e as escolhas acima ficam dentro dos contratos.
**How to apply:** em specs sobre o ciclo do microfone, segundo plano ou R3, partir destas regras. Pendências irmãs: OPR-071 (volta do segundo plano), OPR-072 (o modo Constante não move o cursor do VM, então o reposition de Constante -> Voz não é observável no VM), OPR-073, OPR-074. Ver [[retomada-continua-decisoes]].
