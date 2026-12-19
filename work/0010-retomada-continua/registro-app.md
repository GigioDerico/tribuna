# Registro da construção — Parte B (interface), worktree .tools/worktrees/0010-interface

- Feito: B1 a B5. `Start(tokenIndex)` com `ResetPosition` antes do microfone; `rebuildAligner()`; `startReading`/`restartReading`/`startInConstantMode`/`startFrom` com guarda `startRequest` (sem cancelar corrotina); zera `elapsedMs`/`warning` ao reabrir de `Finished`; `manageFinish()` com 2 s; `voicePrepareFailed`; `VoicePrepareFailedOverlay`; `strings.xml` (3 strings); `PrompterScreen` (painel, `isAtEnd` só em `Finished` no modo Voz); `TribunaApp` (3 ligações).
- Testes: patch `testes-app.patch` aplicado (`PrompterInicioEFimTest` novo, `ReadingStateMachineTest` com `Start(tokenIndex = 0)`).
- Desvios:
  1. O vermelho de B1 NÃO foi executado: escrevi o código antes de rodar o Gradle. O vermelho esperado é de compilação (símbolos ausentes); só o verde foi medido.
  2. Prévias do Compose (exigência do agente) NÃO criadas para o painel novo: o projeto não tem `ui-tooling-preview` e dependência nova está vetada pelo plano. Pendência para o orquestrador decidir.
  3. `setText` também zera `reconciler` e `tail` (junto com `alignState`); não está no plano, é inofensivo.
- Comando (na worktree, JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME do plano):
  `./gradlew.bat --offline :app:testDebugUnitTest :app:ktlintCheck` -> BUILD SUCCESSFUL in 25s; 50 testes, 0 falhas, 0 erros, 0 ignorados (somados dos XML de resultado); ktlint verde. Aviso antigo: `LocalClipboardManager` deprecated (EditorScreen, fora da Parte B).
- Não rodados: lint, verifyMergedManifest, assembleDebug (depois da junção). Sem commit, sem APK.
