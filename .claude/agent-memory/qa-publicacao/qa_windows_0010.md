---
name: qa-windows-0010
description: QA da 0010 no Windows (cópia em scratchpad, script de quebras, APK debug com certificado diferente)
metadata:
  type: project
---

Tarefa 0010 (2026-12-19): QA sem aparelho (adb vazio), Windows, Git Bash. Resultado PASSOU nos comandos; aparelho pendente.
- Quebras Q2 em cópia: robocopy (`//E //XD .git .tools build .gradle .kotlin model-pt //XF local.properties`) para `scratchpad/qa`; Gradle com env JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME de `.tools`; chamar `...\qa\gradlew.bat` com caminho absoluto de barras invertidas via Python (`cmd /c gradlew.bat` falha). Com `-q` o console não lista testes: ler os XML (`core/build/test-results/test`, `app/build/test-results/testDebugUnitTest`). Script reaproveitável: `work/0010-retomada-continua/evidencias/quebras-qa.py`. 7 quebras + suíte completa em ~8 min.
- APK debug da árvore principal e `.tools/apks/*-retomada-local.apk` têm certificados debug diferentes: não atualiza por cima, desinstalar antes.
- `apksigner.bat` precisa de JAVA_HOME no PATH; `strings` não existe no Git Bash.
- Quebras 0010 usadas: C1, C5, V3, V6, V7, V9, V10. Variar na próxima: C3, C8, V1, V8, V11-V17.

Tarefa 0012 (2026-12-19): sem aparelho de novo (adb vazio). Quebras feitas na árvore principal (não em cópia) com `work/0012-pausa-troca-modo/evidencias/qa/quebras-qa.py` (grava bytes, restaura em `finally`, confere sha1; arquivos do app são CRLF/LF mistos, o script trata). Suíte `:app` 85 testes em ~1 min por quebra. Usadas: Q1-Q6 do AC19. APK debug 0012 tem o mesmo certificado debug da 0010 (SHA-256 1c8233b2...). Modelo real em `assets/model-pt/final.mdl` (13.549.849 bytes), não `am/final.mdl`. Não copiar APK de 86 MB para a pasta da tarefa.
