---
name: pausa-troca-modo-0012
description: Decisões do PLAN da 0012 — guarda de Ready no executor de StartCapture, captura órfã fechada no startFrom, micRetryRequest separado, aviso dentro do PauseOverlay; prova em cópia via git archive
metadata:
  type: project
---

PLAN da 0012 (2026-12-19), em `work/0012-pausa-troca-modo/impl_plan.md`:

- `ModeChanged(newMode, cursor)` com o cursor obrigatório. `End` emite `EndSession, StopCapture` nos dois modos. A ordem importa, porque o fake lança em `stopCapture` com sessão ativa.
- A guarda de `Ready` antes de `startCapture` fica no executor do ViewModel, não na máquina, que é pura e não conhece o motor.
- A defesa do AC16 é `closeOrphanCapture()` no `startFrom`, só em Idle ou Finished. Ela fecha e reabre o microfone, em vez de aceitar `Capturing`, porque uma sessão órfã quebraria o `beginSession`.
- "Tentar de novo" na pausa usa o contador próprio `micRetryRequest`. Reaproveitar `startRequest` faria `onActivityStop` cancelar Iniciar pendente (OPR-027, fora de escopo).
- O aviso fica dentro do `PauseOverlay`. Um painel sobreposto deixa os toques vazarem: o `background` não consome toque.
- A verificação de UI é captura de tela do QA, porque o app não tem `androidTest`. Para reproduzir: revogar `RECORD_AUDIO`, iniciar em Constante, pausar e trocar para Voz. O `VoskEngine` fica em Ready e emite `Error(null)`.

**Prova em cópia sem worktree:** `git archive HEAD -- . ':(exclude)app/src/main/assets/model-pt' ':(exclude)etapa0' | tar -x`, mais `etapa0/eventos` e `etapa0/textos`. O `:core:test` exige `etapa0/eventos/retomada-0010`. Depois, `git init` na cópia. No runner Q2 em Python, chame `cmd /c <caminho absoluto>\gradlew.bat`: com `gradlew.bat` relativo, o Gradle não roda e tudo "sobrevive" em silêncio.

**Why:** o coordenador cobrou que o arquiteto não altere código fora de `work/` e `registers/`; a prova deve ficar no scratchpad.

**How to apply:** em tarefas de ViewModel, repetir a prova na cópia e entregar só o patch de testes e as evidências em `work/`. Ver [[retomada-continua-0010]], [[prova-do-plano-em-copia]].
