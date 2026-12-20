# Resultado de teste — 0012-pausa-troca-modo

**QA:** qa-publicacao · **Data:** 2026-12-19 · **Resultado: PASSOU nos comandos (AC1–AC16, AC18, AC19). AC17 NÃO VERIFICADO (sem aparelho).**

## Ambiente

- Windows 11, Git Bash, árvore principal (base `1a09e66` + alterações não commitadas, revisão APROVADA).
- Gradle `--offline`, JAVA_HOME `.tools/jdk/jdk-21.0.6+7`, ANDROID_HOME `.tools/android-sdk`, GRADLE_USER_HOME `.tools/gradle_home`.
- Aparelho: nenhum. `adb.exe devices` devolveu lista vazia. Voz: nenhuma (testes de unidade com `FakeSpeechEngine`).

## 1. Gates

Comando: `./gradlew.bat --offline testDebugUnitTest lint ktlintCheck verifyMergedManifest :app:assembleDebug --rerun-tasks` → `BUILD SUCCESSFUL in 1m 6s`, 94 tarefas, todas executadas. Saída: `evidencias/qa/gates.txt`.

- Testes (contagem dos XML): `:app` 85 testes, 0 falhas, 0 erros, 0 ignorados; `:core` 134, 0, 0, 0. Total 219.
- `verifyDebugMergedManifest` e `verifyReleaseMergedManifest`: OK, só `android.permission.RECORD_AUDIO`.
- `lint`: 0 erros, 2 avisos (os 2 antigos, DataExtractionRules e ObsoleteSdkInt). `ktlintCheck`: passou.

## 2. Quebras Q1–Q6 (AC19)

Aplicadas na árvore principal, uma por vez, por `evidencias/qa/quebras-qa.py` (grava bytes, restaura no `finally`; sem `git checkout`). Cada rodada: `:app:testDebugUnitTest --continue`, 85 testes. Resumo: `evidencias/qa/quebras-resumo.txt`; saídas em `evidencias/qa/quebras/`.

| Quebra | Resultado | Testes vermelhos |
|---|---|---|
| Q1: sem `StopCapture` em `ModeChanged(Constant)` | VERMELHO (5) | `modeChanged_voiceToConstantInPaused_…`, `sondaDoRevisor_…`, 3 `microfone_*` |
| Q2: sem `StopCapture` em `End` no modo Constante | VERMELHO (1) | `end_closesSessionAndCaptureInBothModes` |
| Q3: `StartCapture` antes de `ResetPosition` | VERMELHO (1) | `modeChanged_constantToVoiceInPaused_repositionsBeforeOpeningTheMicrophone` |
| Q4: guarda de `Ready` trocada por `if (true)` | VERMELHO (9) | `constanteParaVoz_comMotorFalho/Preparando`, 6 `tentarDeNovo*`, `usarSoConstanteNaPausa_…` |
| Q5: `ModeChanged(Voice)` em Idle emite `StartCapture` | VERMELHO (2) | `trocarDeModoNoEditor_naoTocaOMicrofone`, `modeChanged_inIdle_…` |
| Q6: sem filtro de sessão no `Partial` | VERMELHO (2) | `voltaParaVoz_falaDaSessaoAntigaNaoMoveOCursor` (novo), `reiniciarNoFim_parciaisAtrasados…` (0010) |

Restauração: `sha1sum` dos 3 arquivos de `viewmodel/` igual ao salvo antes (`SHA1-OK`, `evidencias/qa/sha1-antes.txt`). Depois, `:app:testDebugUnitTest --rerun-tasks`: 85 testes, 0 falhas (`evidencias/qa/pos-restauracao.txt`). Cada quebra deixou pelo menos um teste novo vermelho.

## 3. Critérios

| AC | Resultado | Evidência |
|---|---|---|
| AC1–AC4 | PASSOU | testes de `ReadingStateMachineTest` verdes; Q1, Q2, Q3, Q5 os derrubam |
| AC5–AC9 | PASSOU | `PrompterPausaTrocaModoTest` verde; Q1, Q6 derrubam |
| AC10–AC16 | PASSOU | idem; Q4 derruba AC10, AC11, AC13–AC15 |
| AC17 | **NÃO VERIFICADO** | sem aparelho/emulador; sem `androidTest`. Roteiro abaixo |
| AC18 | PASSOU | seção 1; nenhum teste existente editado (diff de `ReadingStateMachineTest` só acrescenta) |
| AC19 | PASSOU | seção 2 |

Contagem (Q3/Q7): AC8 usa 3 Partial e 1 Final da sessão A; AC9 exige P ≥ 10; AC12 tem 6 casos (tabela). Não reexecutei a leitura desses testes além de rodá-los: a contagem vem do `code_review.md` e do nome dos testes, não de nova medição minha.

## 4. APK debug

`.tools/apks/tribuna-0.1.0-debug-0012-pausa-troca-modo.apk` (86.432.111 bytes), copiado de `app/build/outputs/apk/debug/app-debug.apk` gerado no gate (antes das quebras). Saída: `evidencias/qa/apk.txt`.

- SHA-256 do APK: `fe900bf6e8ee7f5627c1306fb2b24845380e1c6f0df4b24000e217ea907888b8`
- `aapt dump permissions`: só `android.permission.RECORD_AUDIO`. Pacote `io.github.gigioderico.tribuna.debug`, versionName 0.1.0, minSdk 26, target 36.
- `assets/model-pt/final.mdl`: 13.549.849 bytes, SHA-256 `3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147`, igual ao de `app/src/main/assets/model-pt/final.mdl`.
- ABIs com `libvosk.so` e `libjnidispatch.so`: arm64-v8a, armeabi-v7a, x86, x86_64.
- Certificado (apksigner): Android Debug, SHA-256 `1c8233b2…584709`, o mesmo do APK da 0010 (atualiza por cima sem desinstalar). Obs.: o APK `…-retomada-local.apk` não foi comparado nesta rodada.
- Não rodei `apkanalyzer`; usei `aapt`, `unzip` e `apksigner`.

## 5. NÃO verificado

- **AC17**: tela do aviso no aparelho (texto, botões, alvos ≥ 48 dp). O código tem `heightIn(min = 48.dp)` (leitura do revisor), sem confirmação em execução.
- Comportamento do `VoskEngine` real quando `startCapture` falha sem permissão (Error(null) e motor em Ready) e do "Tentar de novo" com o modelo real.
- Posição do cursor na volta para Voz no aparelho (OPR-072, fora do escopo).
- Voz humana, rotação, segundo plano, pisca do aviso durante o preparo (achado 2 da revisão, OPR-074).
- Release/AAB: fora desta etapa.

## Roteiro manual para o humano (AC17)

1. Instalar `.tools/apks/tribuna-0.1.0-debug-0012-pausa-troca-modo.apk` (`adb install -r`; mesma assinatura da 0010).
2. `adb shell pm revoke io.github.gigioderico.tribuna.debug android.permission.RECORD_AUDIO` (mata o processo). Abrir o app de novo.
3. Editor: colar um texto de `etapa0/textos/`, escolher Constante, tocar Iniciar. Pausar e tocar "Mudar para Modo Voz".
4. Esperado: aviso "O reconhecimento de voz não está disponível agora." com "Tentar de novo" e "Usar só o modo Constante"; "Reiniciar do Início" e "Concluir e Voltar ao Editor" continuam. Capturar a tela; medir alvos (≥ 48 dp) com `adb shell uiautomator dump` ou Layout Inspector. Testar também com fonte do sistema grande.
5. Tocar "Usar só o modo Constante": aviso some, modo Constante, microfone fechado.
6. `adb shell pm grant io.github.gigioderico.tribuna.debug android.permission.RECORD_AUDIO`, voltar a Voz na pausa, tocar "Tentar de novo": aviso some; Retomar leva a Reading.
7. Também: Voz → pausar → Constante → Encerrar → Iniciar em Voz deve ler (a sonda do AC5); indicador de microfone do Android apagado enquanto em Constante ou no Editor.
