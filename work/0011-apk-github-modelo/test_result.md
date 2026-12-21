**Resultado: PASSOU nos critérios verificáveis sem aparelho (AC1–AC6, AC8b, AC9 parcial). AC7 e AC8 NÃO VERIFICADOS (sem aparelho). AC9 release NÃO VERIFICADO (cache offline).**

# Testes — 0011-apk-github-modelo

**Responsável:** qa-publicacao · **Data:** 2026-12-21 · **Commit testado:** `5351c47` (HEAD de `main` = `origin/main`; run do GitHub `50659716042`, `headSha` = `5351c470054125c88093b6ea0516e255182e5c30`)

## Ambiente

| Item | Valor |
|---|---|
| Aparelho(s) | **nenhum**: `adb devices` com lista vazia (`evidencias/adb-devices.txt`) |
| Ambiente acústico / voz / distância | não aplicável (sem aparelho) |
| Máquina | Windows 11, Git Bash; Gradle `--offline`, `JAVA_HOME=.tools/jdk/jdk-21.0.6+7`, `ANDROID_HOME=.tools/android-sdk`, `GRADLE_USER_HOME=.tools/gradle_home` |
| Cópias | artefato em `scratchpad/ci0011/`; clone novo de `origin/main` em `scratchpad/clone-0011-1797849775/` (descartável; os blobs `final.mdl` do clone foram trocados só no passo AC3b) |

## Execução

| Suíte / comando | Resultado | Evidência |
|---|---|---|
| `testDebugUnitTest lint ktlintCheck :app:verifyMergedManifest :app:assembleDebug --rerun-tasks` no clone novo | BUILD SUCCESSFUL em 2m24s, 95 tarefas executadas; XMLs de teste: 258 casos, 0 falhas, 0 ignorados | `evidencias/ac2-clone-build.txt` |
| mesmo comando na cópia principal (sem `--rerun-tasks`, a maioria UP-TO-DATE) | BUILD SUCCESSFUL, exit=0 | `evidencias/gates.txt` |
| `-p build-logic test --rerun-tasks` (principal) | BUILD SUCCESSFUL, 39 casos (7+11+12+9), 0 falhas | `evidencias/buildlogic.txt` |
| `:app:assembleRelease` | **FALHOU por ambiente**: `produceReleaseComposeMapping ... Could not download compose-group-mapping-2.4.21.jar / asm-tree-9.9.1.jar / asm-9.9.1.jar: No cached version available for offline mode`. Sem workaround de rede | `evidencias/release.txt` |
| `connectedDebugAndroidTest` | não rodado: sem aparelho | n/a |

## Critérios de aceite

| Critério | Como foi executado | Resultado | Evidência |
|---|---|---|---|
| AC1 repositório coerente | No clone novo de `origin/main` (5351c47): `git add --renormalize . && git status --porcelain`. Desvio: o spec pede a cópia principal, mas o plano (B3.5) proíbe renormalize nela por causa de arquivos de outras tarefas; a prova foi no clone | PASSOU. Única linha: `M  etapa0/gradlew.bat` (R5/OPR-078, conhecida). 0 linhas de `model-pt` | `evidencias/ac1-renormalize.txt` |
| AC2 clone novo | `git clone https://github.com/GigioDerico/tribuna.git` (com os filtros LFS neutralizados, e o repositório não tem regra `filter=lfs`). `git lfs ls-files`: vazio. 15 tamanhos de `git ls-files app/src/main/assets/model-pt` conferem. 0 arquivos com `version https://git-lfs` em `app/` e `etapa0/app/`. SHA-256 dos 15 contra `app/model-assets.tsv`: 15 ok. `:app:assembleDebug` OK, e `unzip -lv` do APK do clone lista os 15 arquivos com os tamanhos da referência | PASSOU | `ac2-lfs.txt`, `ac2-sizes.txt`, `ac2-clone-build.txt`, `ac2-clone-unzip.txt` |
| AC3(a) | `verifyDebugModelAssets: app-debug.apk OK, 15 arquivos de assets/model-pt conferidos (tamanho e sha256)`, exit 0, no clone e no log do CI | PASSOU | `ac2-clone-build.txt` |
| AC3(b) | No clone, `final.mdl` trocado pelo ponteiro de `1a09e66` (133 B, `stat`=133); `:app:assembleDebug`: `codigo=1`, `app-debug.apk: assets/model-pt/final.mdl é um ponteiro do Git LFS: tamanho 133, esperado 13549849`. Isso também prova que o `assemble` depende da verificação | PASSOU | `ac3b-neg.txt` |
| AC4 checagem barra a publicação | Leitura de `.github/workflows/android.yml` (único arquivo em `workflows/`; `release.yml` removido): `Verify voice model in APK` (l.39) vem depois de `Build Debug APK` (l.36) e antes de `Upload APK artifact` (l.42). `publish` com `needs: build` e `if` de push de tag `v*`; é o único job com `softprops/action-gh-release` (l.68) | PASSOU | trecho acima; clone |
| AC5 CI sem publicar | `gh run view 50659716042`: `conclusion=success`; job `Build and verify APK` success; `Publish GitHub Release` skipped. Log contém `verifyDebugModelAssets: app-debug.apk OK, 15 arquivos de assets/model-pt conferidos`. `gh release list` antes e depois: `v0.1.1 Latest` e `v0.1.0`, iguais. O run é do último commit da tarefa em `origin/main` (5351c47). Avisos do run: depreciação do Node 20 e falha ao salvar cache do Gradle (`Our services aren't available right now`, indisponibilidade do GitHub); nenhum reprova o job | PASSOU | saída dos comandos `gh` (acima), `ac6-*` |
| AC6 artefato tem o modelo | `gh run download 50659716042 -n tribuna-debug-apk` em diretório novo: `app-debug.apk`, 86432111 bytes, SHA-256 `d350b6a1…462a`. `unzip -lv | grep assets/model-pt/`: 15 arquivos com os tamanhos da referência (final.mdl 13549849). Extraídos, os 15 batem em tamanho e SHA-256 com `app/model-assets.tsv`; 0 contêm `version https://git-lfs` | PASSOU | `ac6-unzip.txt`, `ac6-sha.txt`, `ac6-apk-sha256.txt` |
| AC7 Voz no aparelho, instalação limpa | Não executado: sem aparelho | **NÃO VERIFICADO** | `adb-devices.txt` |
| AC8 atualização sobre modelo quebrado | Não executado: sem aparelho. Risco R2 do plano (Vosk com ponteiro pode derrubar o nativo, e o auto-reparo não rodar) segue **aberto** | **NÃO VERIFICADO** | n/a |
| AC8b assinatura (informativo) | `apksigner verify --print-certs` nos APKs abaixo. **Certificados diferentes**: v0.1.1 publicada `201bf457…6771` (SHA-256 `201bf4572d148148a8fbf17cd14662386ccb52b9b524de06d33a9c8c33fc6771`); APK do CI (AC6) `16c2856f5a1f1e0ad44145ac23cea484cccb746c78304012ab350ee260452bfc`; APK local da 0012 (`.tools/apks`) `1c8233b2…4709`. Os três são `CN=Android Debug` com chaves diferentes. Consequência: quem tem a v0.1.1 instalada não atualiza por cima do APK do CI (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), e o APK do CI também não atualiza sobre os APKs locais. Alimenta o portão 4 e o OPR-069 | REGISTRADO (não reprova) | `ac8b-v011-cert.txt`, `ac8b-ci-cert.txt`, `ac8b-0012-cert.txt` |
| Permissões do APK do CI | `aapt2 dump permissions app-debug.apk`: só `android.permission.RECORD_AUDIO` (pacote `io.github.gigioderico.tribuna.debug`) | PASSOU | `ac-perm-ci.txt` |
| AC9 nada regrediu | `testDebugUnitTest lint ktlintCheck :app:verifyMergedManifest` com sucesso (acima), debug e release do manifesto OK só com `RECORD_AUDIO`. **Tamanho do release (<80 MB): NÃO VERIFICADO**: o `assembleRelease` não roda offline. O único dado é o `app-release.apk` antigo de 2026-11-11 (74347762 bytes, fora do commit testado), que não vale como medida deste commit. O APK debug do CI tem 86432111 bytes (> 80 MB), mas a meta é do release/AAB | PASSOU nos gates; **tamanho NÃO VERIFICADO** | `ac2-clone-build.txt`, `release.txt` |

## Métricas da Etapa 0

Não aplicável.

## Teste falso (Q2)

- Quebra proposital desta etapa: `final.mdl` do clone trocado pelo ponteiro de 133 B; a tarefa `verifyDebugModelAssets` reprovou o build (`codigo=1`, mensagem com `final.mdl`, 133 e 13549849). Desfeita: o clone é descartável e a árvore principal não foi tocada.
- Quebras no código de `ModelAssetsCheck`: **não repeti**. O `code_review.md` registra 22 quebras (Q01–Q16 e outras). Duas ficaram verdes: Q03 (todo tamanho errado vira "ponteiro") e Q15 (caminho vazio aceito), tratadas como achados 1 e 2 do revisor. Não confirmei o destino desses achados.

## Contagem (Q3/Q7)

- Arquivos do modelo conferidos: 15 em cada APK (CI e clone), por tamanho e SHA-256. Contagem: linhas não comentadas de `app/model-assets.tsv`.
- Testes: 258 casos nos XMLs do clone (`app`, `core` e `build-logic` incluídos nos XMLs lidos), 0 falhas; 39 no `build-logic` (cópia principal).

## Observações

- O comando do spec `unzip -lv <apk> 'assets/model-pt/*'` no `unzip` do Git Bash lista só 9 arquivos (não entra em `ivector/`). Usei `unzip -lv <apk> | grep assets/model-pt/` (15 linhas). Quem rodar o comando literal vai ver 9 e achar que faltam 6.
- O APK do CI tem certificado diferente de qualquer APK local: para o AC8 (instalar A e B por cima) os dois APKs têm de ser gerados na mesma máquina, como o spec manda; não usar o do CI como B sobre um A local.

## Não testado

- **AC7**: instalação limpa e Voz no aparelho. Roteiro: `adb uninstall io.github.gigioderico.tribuna.debug; adb install scratchpad/ci0011/app-debug.apk`; concluir a preparação; ler o início de `etapa0/textos/T01` em Voz (cursor avança >= 10 palavras); `adb shell run-as io.github.gigioderico.tribuna.debug ls -l files/model-pt/final.mdl` deve mostrar 13549849.
- **AC8**: `git worktree add <dir> 1a09e66`, `assembleDebug` ali (A) e conferir 133 B no `unzip`; B = debug do commit final na mesma máquina; instalar A, concluir a preparação, `ls -l` = 133; `adb install -r` do B sem limpar dados; ler T01 em Voz (>= 10 palavras) e `ls -l` = 13549849. Se falhar ou o app cair, é bloqueante (OPR-070, risco R2).
- **AC9, tamanho do release**: rodar `:app:assembleRelease` com rede ou cache do `compose-group-mapping-2.4.21`, `asm-tree-9.9.1` e `asm-9.9.1`, e `stat -c %s app/build/outputs/apk/release/app-release.apk` abaixo de 83886080. Também não rodei `verifyReleaseModelAssets` nem `verify16kAlignment`.
- `connectedDebugAndroidTest`, `etapa0/gradlew.bat` (OPR-078) e o lado do release da verificação do modelo.
