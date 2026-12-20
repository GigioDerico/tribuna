# Registro da construção — 0011 (motor-voz)

Nada comitado nem em stage, exceto `git rm` de `.github/workflows/release.yml` (stage). Binários do modelo NÃO foram para o stage.

## Feito
- Teste primeiro: `ModelAssetsCheckTest.kt` (12 casos). Antes do código: `e: ...ModelAssetsCheckTest.kt:25:9 Unresolved reference 'ModelAssetsCheck'` (vermelho). Depois de `ModelAssetsCheck.kt` + `app/model-assets.tsv`: `tests="12" skipped="0" failures="0"`.
- `ModelAssetsCheck.kt`, `VerifyModelAssetsTask.kt` (novos); `AndroidVerificationsPlugin.kt`: `verify<Variante>ModelAssets`, agregado `verifyModelAssets` (fora do `check`), `assemble<Variante>` depende da verificação.
- `app/model-assets.tsv`: 15 linhas, texto idêntico ao do plano (diff vazio); B3.1: tamanho+sha256 da cópia de trabalho de `app/` batem; os 15 de `etapa0/app/` idênticos à referência (`ETAPA0_IDENTICA`).
- `.gitattributes`: 2 regras `binary` anexadas (edição de arquivo, sem staging).
- `.github/workflows/android.yml` (texto exato do plano), `release.yml` removido por `git rm`. README: seção "Clonar e compilar".
- Não editados: `docs/TRD.md`, `AGENTS.md`.

## Comandos e saída
- V1 `./gradlew --offline -p build-logic test --tests '*ModelAssetsCheckTest'`: BUILD SUCCESSFUL, 12/12. Suíte inteira `-p build-logic test`: BUILD SUCCESSFUL.
- V2 `./gradlew --offline testDebugUnitTest lint ktlintCheck :app:verifyMergedManifest`: BUILD SUCCESSFUL.
- V2 `:app:assembleDebug :app:verifyDebugModelAssets`: `verifyDebugModelAssets: app-debug.apk OK, 15 arquivos de assets/model-pt conferidos (tamanho e sha256)`, BUILD SUCCESSFUL. Sem ciclo (R1 não ocorreu).
- V2 `:app:assembleRelease`: FALHOU por ambiente, não por código: `produceReleaseComposeMapping ... Could not download compose-group-mapping-2.4.21.jar / asm-tree-9.9.1.jar / asm-9.9.1.jar: No cached version available for offline mode`. PENDENTE (precisa rede ou cache). `--dry-run` confirma a ordem `packageRelease -> verifyReleaseModelAssets -> assembleRelease`. Tamanho do release (<80 MB) não medido; o `app-release.apk` local é o antigo (74347762).
- V4 (prova negativa) em cópia descartável do working tree (scratchpad `neg-1797788453`, com o código novo; cópia sem commit) com `final.mdl` de 133 B (`git show 1a09e66:...`): `codigo=1`, `app-debug.apk: assets/model-pt/final.mdl é um ponteiro do Git LFS: tamanho 133, esperado 13549849`. Controle positivo: V2 acima, `codigo=0`.
- V3 (renormalize em clone do commit local): PENDENTE, depende do commit local que inclui os blobs.
- V5, V6 (leitura do yml, pode ser feita), V7, V8: pendentes (push / aparelho). `android.yml` não foi validado por run.

## Desvios
- V4 rodou em cópia do working tree, não em clone de commit (não há commit). Sem outro desvio.

## Pendente para o orquestrador (confirmar com o humano)
Staging dos 21 blobs de `model-pt/` (`git rm -r --cached` + `git add` de `app/` e `etapa0/app/`, plano B3.3), `git lfs ls-files` vazio, `git diff --cached --stat`, commit local (B5.2) com caminhos explícitos, depois V3. Os ganchos do git-lfs seguem instalados; `.gitattributes` já está pronto.
