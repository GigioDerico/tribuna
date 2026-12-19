---
name: q2-script-gradle-etapa0
description: Como rodar lotes de quebras Q2 na etapa0 sem falso verde — script python em scratchpad, apagar test-results antes, distinguir "não compilou", git checkout depois
metadata:
  type: reference
---

Na 0003 (2026-10-11), o lote de quebras funcionou bem assim:

- O script fica em scratchpad. Ele recebe uma lista `(id, arquivo, texto_exato, troca)`, confere que o texto aparece uma vez só, grava, apaga `app/build/test-results/testDebugUnitTest` e `build-logic/build/test-results/test` e roda `./gradlew testDebugUnitTest --continue` (o raiz cobre `:app`, `:core` e o build incluído `build-logic`, 145 casos no app + build-logic). Depois lê os XMLs e restaura com `git checkout -- <arquivo>` num `finally`.
- Se não apagar os XMLs, um erro de compilação deixa os resultados antigos no lugar e a quebra parece "verde". O script marca "NÃO COMPILOU" quando o log tem `e: file://`.
- Cada execução leva uns 20 s. 50 quebras dão uns 17 min em segundo plano.
- Quebra por comando (manifesto, `dependsOn`): trocar com `python3 -I -c` e caminho por argumento. Heredoc com aspas triplas aninhadas quebrou uma vez. Depois de mexer no `build-logic`, rode o `--dry-run` de novo após o checkout para confirmar que voltou.
- No zsh, `--include=*.kt` sem aspas falha com "no matches found". Use `--include='*.kt'`.

Relacionado: [[q2-cobrir-todos-eventos-sessao]], [[q2-variantes-guardas-alinhador]].
- Rodada 3 da 0003: `rm -rf` encadeado com `./gradlew` num mesmo comando foi negado pela permissão. Rode o gradle sozinho. Com `--rerun-tasks`, os XMLs são reescritos; confira o mtime deles num script de contagem. `--offline` funciona (cache completo). Com `-q`, cada quebra leva uns 30 s.
- 0005 (ferramentas Python, worktree): runner em paralelo em N cópias por `git archive HEAD etapa0/ferramentas etapa0/textos etapa0/core/src/test/resources` (o worktree fica intocado). 6+4 workers: 240 quebras em ~70 min (o `test_sincronizar` é lento). A pasta de cópias tem de ser diferente por lote (variável de ambiente), porque o runner apaga a dele. Uma quebra ★ ainda é feita no próprio worktree com `git checkout` depois, como o processo pede.
- 0004 (ferramentas Python): mesmo esquema com `testar.py` por subprocess (~3–25 s cada); a tabela do plano pode ser lida direto do impl_plan (regex na linha `| ID | `arq` | de | para | vermelha |`, ⏎ = quebra de linha). Para Kotlin→referência→Python, regenere numa cópia por `git archive`, nunca no diretório versionado.
- 0010 r2 (Windows, Git Bash): no `subprocess.run` do Python, chame `gradlew.bat` pelo caminho absoluto com barra invertida; `cmd /c gradlew.bat` com `cwd` falha ("não é reconhecido"). Ambiente: `JAVA_HOME`, `ANDROID_HOME` e `GRADLE_USER_HOME` de `.tools`. Cópia por `tar --exclude` (.git .tools build local.properties) leva uns 126 MB; quebra por módulo leva uns 30 s.
