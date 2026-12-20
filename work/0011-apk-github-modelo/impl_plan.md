# Plano — 0011-apk-github-modelo

**Autor:** arquiteto · **Data:** 2026-12-20 · **Spec:** `spec.md` (aprovação automática, 2026-12-19) · **Aprovação:** automática, pendente de conferência

## Resumo

Os seis arquivos de `model-pt/` que hoje são ponteiros LFS voltam a ser blobs comuns do git (D1 = git normal). Não há filtro LFS, `lfs: true` nem `git-lfs` no clone, e `.gitattributes` marca o modelo como `binary`. Uma verificação nova do `build-logic`, `verify<Variante>ModelAssets`, lê o APK gerado e confere os 15 arquivos contra `app/model-assets.tsv` (caminho, tamanho e SHA-256). O `assemble<Variante>` depende dela. O workflow passa a compilar e verificar em todo push, PR e disparo manual, e guarda o APK como artefato. A publicação vira um job separado, só para tag `v*`, que depende do job de build.

## Evidência levantada no PLAN (2026-12-19/20)

Os comandos rodaram na cópia principal (`main` = `origin/main` = `1a09e66`).

**`.gitattributes`** (completo; `.git/info/attributes` não existe):

```
* text=auto eol=lf
*.tsv text eol=lf
*.txt text eol=lf
*.kt text eol=lf
*.kts text eol=lf
*.xml text eol=lf
*.md text eol=lf
```

**`git lfs ls-files`** (git-lfs 3.8.1, git 2.56.0.windows.4). Seis arquivos em `app/` e quinze em `etapa0/app/` são ponteiros:

```
d81023936f * app/src/main/assets/model-pt/Gr.fst
8b45be1fa7 * app/src/main/assets/model-pt/HCLr.fst
85353085fa * app/src/main/assets/model-pt/README
ca8970bc50 * app/src/main/assets/model-pt/disambig_tid.int
3e10e43ec0 * app/src/main/assets/model-pt/final.mdl
28dcdc395b * app/src/main/assets/model-pt/ivector/final.dubm
d81023936f * etapa0/app/src/main/assets/model-pt/Gr.fst
... (os 15 de etapa0/app/src/main/assets/model-pt/, todos ponteiros)
```

**Índice, HEAD e cópia de trabalho de `app/src/main/assets/model-pt/`**: `git cat-file -s :<f>`, `git cat-file -s HEAD:<f>`, `stat -c %s <f>`, `sha256sum <f>` e o `oid` do ponteiro:

| Arquivo | índice | HEAD | cópia de trabalho | SHA-256 da cópia de trabalho | Situação no git |
|---|---|---|---|---|---|
| `Gr.fst` | 133 | 133 | 16007119 | `d81023936f5557c06930802b1db4880f56d6ac51b16ed4e5060ceba06895442c` | ponteiro; oid = SHA da cópia |
| `HCLr.fst` | 133 | 133 | 15510922 | `8b45be1fa72913d61e37ac0b411177803848f4cda7728f74139b39acd1c0cf36` | ponteiro; oid = SHA da cópia |
| `README` | 127 | 127 | 29 | `85353085fa2096ef12cac654fa9534b186bef9b56a61f544da3ebfbd006b78bb` | ponteiro; oid = SHA da cópia |
| `disambig_tid.int` | 127 | 127 | 54 | `ca8970bc50b8ae2452749f75f5a12049e511075f9fc3f63acc1526c280a33748` | ponteiro; oid = SHA da cópia |
| `final.mdl` | 133 | 133 | 13549849 | `3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147` | ponteiro; oid = SHA da cópia |
| `ivector/final.dubm` | 131 | 131 | 168048 | `28dcdc395b13a2085d20f7a2e850ef7e5216ba33ded76391b9690dd60f5143de` | ponteiro; oid = SHA da cópia |
| `ivector/final.ie` | 8288887 | 8288887 | 8288887 | `9345786636c358c9539591da71fb685ae82d8a96ce5de533fb8ac5fdafa965f0` | blob comum |
| `ivector/final.mat` | 22575 | 22575 | 22575 | `e310571390a3183718fce914bb022d297777c7ed860892a1812b576a698ec420` | blob comum |
| `ivector/global_cmvn.stats` | 547 | 547 | 547 | `8848c2dcf9919fbb3db574cbce59f980c3b11107c29adfa1fc42a4faed27e1a8` | blob comum |
| `ivector/online_cmvn.conf` | 95 | 95 | 95 | `a2f3571754b64297cb7efb2e7ca3df61995c5a45fcbb97188f90613552bb2dfe` | blob comum |
| `ivector/splice.conf` | 35 | 35 | 35 | `9f0c5f7c82d18eaf25d8bce470efa9f7741f88411fe428774bc0a9bb69a24756` | blob comum |
| `mfcc.conf` | 153 | 153 | 153 | `d3d4c517da7e6d02ed85803eebf77bca3f7f48c9ab6dc035013250b36187f274` | blob comum |
| `phones.txt` | 1923 | 1923 | 1923 | `dc207b906747b59e9e3da0af30e8f8d6712c9897ad7df06929d4b2cae7ee13f1` | blob comum |
| `uuid` | 96 | 96 | 96 | `0b3eba174fb5e02d48516268542574c100bb90dbe50485fe7e730594c68795d8` | blob comum |
| `word_boundary.int` | 2481 | 2481 | 2481 | `b8f981d84d8765fb15003ac54ec0f9599efa65a00d6d4d60086e5969ad45ff01` | blob comum |

- Em `etapa0/app/src/main/assets/model-pt/`, os 15 arquivos da cópia de trabalho têm tamanho e SHA-256 idênticos aos de `app/`, e os 15 SHA-256 batem com os oids dos ponteiros (`diff` vazio). Os arquivos locais são o modelo original, confirmado por hash e não só por tamanho.
- `README` e `disambig_tid.int` não têm `\r` nem NUL. `final.mdl`, `Gr.fst`, `HCLr.fst` e `final.dubm` têm NUL nos primeiros 8000 bytes, por isso o git já os trata como binários.
- O `app-debug.apk` local (2026-12-19, 86415275 bytes) traz os 15 arquivos com os tamanhos da tabela, em DEFLATE (tipo 8). O `app-release.apk` local (2026-11-11) tem 74347762 bytes.
- `git lfs fsck`: `Git LFS fsck OK`. Os ganchos `pre-push`, `post-checkout`, `post-commit` e `post-merge` estão instalados. `git lfs env`: `Endpoint=https://github.com/GigioDerico/tribuna.git/info/lfs (auth=basic)`.

**D2, servidor LFS.** A consulta foi feita na API batch do LFS com `operation: download`, sem autenticação (repositório público, `GET /repos/GigioDerico/tribuna` = 200). A API só devolve os links, sem baixar nem gravar nada. Resultado para os 15 oids distintos:

```
0b3eba174f 96 OK          8b45be1fa7 15510922 OK    b8f981d84d 2481 OK
28dcdc395b 168048 OK      9345786636 8288887 OK     ca8970bc50 54 OK
3e10e43ec0 13549849 OK    9f0c5f7c82 35 OK          d3d4c517da 153 OK
85353085fa 29 OK          a2f3571754 95 OK          d81023936f 16007119 OK
8848c2dcf9 547 OK         dc207b9067 1923 OK        e310571390 22575 OK
```

(`OK` = o objeto veio com `actions.download`, ou seja, existe no servidor.) Os objetos estão todos lá. O LFS era viável, e a escolha da D1 abaixo é por mérito, não por falta de objeto.

**Prova da D1 numa cópia descartável** (`git clone` local no scratchpad; nada foi tocado na cópia principal nem no servidor):

1. Cópia dos arquivos reais de `app/` e `etapa0/app/` para o clone.
2. Regras `binary` acrescentadas ao `.gitattributes`.
3. `git rm -r --cached` e `git add` dos dois `model-pt/`, seguidos de commit.
4. Depois do commit, `git add --renormalize . && git status --porcelain` lista só `M  etapa0/gradlew.bat`. Nenhum arquivo de `model-pt/` aparece. O `gradlew.bat` é uma incoerência anterior; ver risco R5 e OPR-078.
5. `git cat-file -s HEAD:<f>` devolve os 15 tamanhos da tabela, e `git lfs ls-files` fica vazio.
6. O pack cresceu de 7,59 MiB para 38,65 MiB depois de `git gc`. O blob de `etapa0/` é o mesmo objeto do de `app/`, então incluir a Etapa 0 não custa nada.

`gh auth status`: logado como `GigioDerico` (keyring). `gh release list`: `v0.1.1 Latest 2026-11-11T21:11:45Z` e `v0.1.0 2026-11-11T18:28:56Z`. Esta é a lista de referência do AC5.

## Decisões do PLAN

| # | Pergunta | Escolha | Porquê |
|---|---|---|---|
| D1 | LFS ou git normal | **Git normal.** Remover o rastreio LFS do modelo (`app/` e `etapa0/app/`), versionar os blobs e marcar `binary` no `.gitattributes`. | (1) O clone e o CI não precisam de `git-lfs` instalado nem de `lfs: true`. O AC2 vira `git clone` e nada mais. (2) Com LFS, cada run do CI baixaria uns 45 MB da cota de banda do dono. A cota grátis é de 10 GiB/mês, e o excedente é cobrado ou bloqueado ([GitHub Docs, Git LFS billing](https://docs.github.com/en/billing/concepts/product-billing/git-lfs); [About storage and bandwidth usage](https://docs.github.com/en/repositories/working-with-files/managing-large-files/about-storage-and-bandwidth-usage)), o que tende ao portão 6. (3) O maior arquivo tem 16 MB, abaixo do aviso de 50 MB e do limite de 100 MB do GitHub. O pack sobe uns 31 MiB, uma vez só. (4) Não há reescrita de histórico: os commits antigos continuam com ponteiros, e os objetos LFS continuam no servidor, onde ocupam 45 MB de armazenamento e não gastam banda. |
| D2 | Objetos no servidor | **Os 15 estão lá** (API batch, acima). | Não há nada a empurrar ao LFS, e nenhum portão é acionado. |
| P1 | Incluir `etapa0/app/.../model-pt` | **Sim**, no mesmo commit. | Os blobs são idênticos aos de `app/`, então o custo é zero. Sem isso, o mesmo risco do achado 3 do brainstorm (renormalize trocando ponteiro por binário sem decisão) continua na Etapa 0. O AC1 cobra só `app/`, e a Etapa 0 é coerência adicional. |
| P2 | Forma da verificação do AC3 | Objeto puro `ModelAssetsCheck` mais a tarefa `VerifyModelAssetsTask` no `build-logic`, uma por variante (`verifyDebugModelAssets`, `verifyReleaseModelAssets`), com o agregado `verifyModelAssets`. `assemble<Variante>` depende da verificação da variante. | Segue o padrão de `NativeLibScan`/`Verify16kAlignmentTask`: lógica testada em JUnit e o mesmo comando na máquina e no CI. Não vai para o `check`, que dispararia o build de release com R8. |
| P3 | Referência | `app/model-assets.tsv`, versionado, fora de `src/main/assets` para não entrar no APK nem no `copyTree`. Tem três colunas (caminho relativo a `assets/`, bytes, SHA-256) e aceita `#` como comentário. | O hash (D3c) é barato: 54 MB lidos uma vez. Ele pega arquivo de mesmo tamanho com outro conteúdo. A tarefa também reprova arquivo em `assets/model-pt/` que não esteja na referência, então trocar de modelo exige atualizar a referência. |
| P4 | Workflow | `release.yml` é substituído por `.github/workflows/android.yml` com dois jobs. `build` roda em push de qualquer branch, PR, tag `v*` e `workflow_dispatch`, com `contents: read`. `publish` tem `needs: build`, `if` de tag `v*` e `contents: write`, e publica o APK baixado do artefato que o `build` verificou. | Atende o AC4 (a publicação depende do job que verifica) e o AC5 (há caminho sem Release). Tira o `workflow_dispatch` do caminho de publicação (brainstorm, achado 6). |
| P5 | Quem executa | `motor-voz` faz todas as tarefas de construção (git, `build-logic`, workflow, README). `interface` não participa. | A tarefa é de build e distribuição do modelo, área do motor de voz (TRD §Instalação do modelo, §Qualidade de código). O plugin de verificações nasceu com ele na 0001. Sem paralelismo: um agente só. |
| P6 | Push | Push comum (fast-forward) para `origin/main` pelo **orquestrador**, só depois do REVIEW **APROVADO**, com `git add` de caminhos explícitos. Sem `--force`. | O AC2 clona o branch padrão, e o AC5 e o AC6 dependem do run desse commit. Antes do review, o código não sobe. A cópia de trabalho tem arquivos de outras tarefas (`registers/`, memória do analista, `work/0012-*`), que não podem entrar. Antes do push, `git log --oneline origin/main..HEAD` só pode listar os commits da 0011 aprovados no REVIEW e o commit de `work/` do orquestrador; qualquer outro (ex.: da 0012, que roda em paralelo na mesma cópia) faz o orquestrador parar e decidir. **Push a `main` fica como decisão humana pendente** (em dúvida, cai num portão). |
| P7 | CIA | **Não há CIA.** | Manifesto, contratos do TRD, chaves do DataStore e regras inegociáveis não mudam. `ModelInstaller` e `VoskModelLoader` não são tocados (o OPR-070 só entra se o AC8 falhar). |

## Arquivos que mudam

| Arquivo | Mudança | Requisito / seção do TRD | Agente |
|---|---|---|---|
| `.gitattributes` | Acrescentar ao fim: `app/src/main/assets/model-pt/** binary` e `etapa0/app/src/main/assets/model-pt/** binary`, com comentário | AC1; TRD §Distribuição ("o modelo fica em assets") | motor-voz |
| `app/src/main/assets/model-pt/{Gr.fst,HCLr.fst,README,disambig_tid.int,final.mdl,ivector/final.dubm}` | Ponteiro LFS → blob real (o conteúdo da cópia de trabalho não muda) | AC1, AC2; TRD §Instalação do modelo 1 | motor-voz |
| `etapa0/app/src/main/assets/model-pt/**` (15) | Ponteiro LFS → blob real (P1) | coerência; TRD §Instalação do modelo | motor-voz |
| `app/model-assets.tsv` (novo) | Referência dos 15 arquivos (texto exato abaixo) | AC3; spec "Referência de tamanhos" | motor-voz |
| `build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/ModelAssetsCheck.kt` (novo) | `parseReference` e `check` puros | AC3; TRD §Qualidade de código | motor-voz |
| `build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/VerifyModelAssetsTask.kt` (novo) | Tarefa Gradle que lê o APK da variante | AC3 | motor-voz |
| `build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/AndroidVerificationsPlugin.kt` | Registrar `verify<Variante>ModelAssets` e o agregado `verifyModelAssets`; `assemble<Variante>` depende da verificação | AC3, AC4 | motor-voz |
| `build-logic/src/test/kotlin/io/github/gigioderico/tribuna/buildlogic/ModelAssetsCheckTest.kt` (novo) | Testes (primeiro) | AC3; Q2/Q3 | motor-voz |
| `.github/workflows/release.yml` → removido; `.github/workflows/android.yml` (novo) | Jobs `build` e `publish` (texto abaixo) | AC4, AC5, AC6 | motor-voz |
| `README.md` | Seção "Clonar e compilar": não precisa de git-lfs; `sdk.dir` em `local.properties` ou `ANDROID_HOME`; o comando `./gradlew :app:verifyDebugModelAssets` | AC2 | motor-voz |
| `work/0011-apk-github-modelo/impl_plan.md` | Registro da construção | PROCESS §3 | motor-voz |

Não mudam: `app/src/main/**/*.kt`, o manifesto, `align/`, os contratos e o DataStore. `etapa0/build-logic` também fica como está: a Etapa 0 está encerrada, e a verificação nova vale só para `:app`.

### Texto exato de `app/model-assets.tsv`

Separador TAB entre as colunas. Final de linha LF, garantido por `*.tsv text eol=lf`.

```
# Referência do modelo vosk-model-small-pt-0.3 em assets/ (0011). Colunas: caminho<TAB>bytes<TAB>sha256.
# Conferida por :app:verify<Variante>ModelAssets. Trocar o modelo exige atualizar este arquivo.
model-pt/Gr.fst	16007119	d81023936f5557c06930802b1db4880f56d6ac51b16ed4e5060ceba06895442c
model-pt/HCLr.fst	15510922	8b45be1fa72913d61e37ac0b411177803848f4cda7728f74139b39acd1c0cf36
model-pt/README	29	85353085fa2096ef12cac654fa9534b186bef9b56a61f544da3ebfbd006b78bb
model-pt/disambig_tid.int	54	ca8970bc50b8ae2452749f75f5a12049e511075f9fc3f63acc1526c280a33748
model-pt/final.mdl	13549849	3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147
model-pt/ivector/final.dubm	168048	28dcdc395b13a2085d20f7a2e850ef7e5216ba33ded76391b9690dd60f5143de
model-pt/ivector/final.ie	8288887	9345786636c358c9539591da71fb685ae82d8a96ce5de533fb8ac5fdafa965f0
model-pt/ivector/final.mat	22575	e310571390a3183718fce914bb022d297777c7ed860892a1812b576a698ec420
model-pt/ivector/global_cmvn.stats	547	8848c2dcf9919fbb3db574cbce59f980c3b11107c29adfa1fc42a4faed27e1a8
model-pt/ivector/online_cmvn.conf	95	a2f3571754b64297cb7efb2e7ca3df61995c5a45fcbb97188f90613552bb2dfe
model-pt/ivector/splice.conf	35	9f0c5f7c82d18eaf25d8bce470efa9f7741f88411fe428774bc0a9bb69a24756
model-pt/mfcc.conf	153	d3d4c517da7e6d02ed85803eebf77bca3f7f48c9ab6dc035013250b36187f274
model-pt/phones.txt	1923	dc207b906747b59e9e3da0af30e8f8d6712c9897ad7df06929d4b2cae7ee13f1
model-pt/uuid	96	0b3eba174fb5e02d48516268542574c100bb90dbe50485fe7e730594c68795d8
model-pt/word_boundary.int	2481	b8f981d84d8765fb15003ac54ec0f9599efa65a00d6d4d60086e5969ad45ff01
```

Depois de gravado, confira contra a cópia de trabalho (passo B3.4).

### Contrato de `ModelAssetsCheck` (build-logic, Kotlin puro)

```kotlin
object ModelAssetsCheck {
    const val LFS_POINTER_PREFIX = "version https://git-lfs"
    const val APK_ASSETS_ROOT = "assets/"

    data class Entry(val path: String, val size: Long, val sha256: String)

    /** Linhas `caminho\tbytes\tsha256`; ignora vazias e as que começam com `#`.
     *  Lança IllegalArgumentException (com o número da linha) se: colunas != 3, bytes não for Long >= 0,
     *  sha256 não for 64 hex minúsculos, caminho repetido, ou nenhuma entrada. */
    fun parseReference(text: String): List<Entry>

    /** Problemas encontrados; lista vazia = OK. Lê cada entrada por ZipFile + stream (conta bytes e calcula
     *  SHA-256 lendo; não confia em ZipEntry.size). Diretórios cobertos = primeiro segmento de cada path
     *  (aqui, `model-pt/`). */
    fun check(apk: File, reference: List<Entry>, assetsRoot: String = APK_ASSETS_ROOT): List<String>
}
```

Mensagens, uma por problema, sempre com o nome do APK:

- Falta: `<apk>: falta assets/model-pt/final.mdl (esperado 13549849 bytes)`.
- Ponteiro LFS, quando os primeiros bytes são `LFS_POINTER_PREFIX`: `<apk>: assets/model-pt/final.mdl é um ponteiro do Git LFS: tamanho 133, esperado 13549849`. Nesse caso não emite também a mensagem de tamanho.
- Tamanho: `<apk>: assets/model-pt/<f> tem tamanho <n>, esperado <m>`.
- Hash, só quando o tamanho bate: `<apk>: assets/model-pt/<f> tem sha256 <x>, esperado <y>`.
- Arquivo fora da referência: `<apk>: assets/model-pt/<f> não está na referência`.

`VerifyModelAssetsTask`:

- `@InputFiles @PathSensitive(RELATIVE) apkDirectory: DirectoryProperty`;
- `@Internal builtArtifactsLoader: Property<BuiltArtifactsLoader>`;
- `@InputFile @PathSensitive(NONE) reference: RegularFileProperty`.

Sem saídas, roda sempre, como a `Verify16kAlignmentTask`. Para cada APK, ela registra `logger.lifecycle("$name: <apk> OK, 15 arquivos de assets/model-pt conferidos (tamanho e sha256)")`. Se houver problema, lança `GradleException` com o título `"$name: modelo de voz no APK reprovado (0011; TRD §Instalação do modelo):"` e uma linha `  - ` por problema. Sem APK, lança `GradleException("$name: nenhum APK em <dir>")`.

Ligação no `AndroidVerificationsPlugin`, dentro do `onVariants`, depois do bloco do manifesto:

```kotlin
val modelAssets =
    project.tasks.register("verify${suffix}ModelAssets", VerifyModelAssetsTask::class.java) {
        group = "verification"
        description = "Confere os arquivos de assets/model-pt do APK contra app/model-assets.tsv (0011)."
        apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
        builtArtifactsLoader.set(variant.artifacts.getBuiltArtifactsLoader())
        reference.set(project.layout.projectDirectory.file("model-assets.tsv"))
    }
modelAssetsAggregate.configure { dependsOn(modelAssets) }
project.tasks.configureEach { if (name == "assemble$suffix") dependsOn(modelAssets) }
```

Registre `modelAssetsAggregate` (`verifyModelAssets`, grupo `verification`) ao lado do `aggregate`, **sem** ligá-lo ao `check`. Atualize o KDoc da classe.

### Texto de `.github/workflows/android.yml`

```yaml
name: Android

on:
  push:
    branches: ['**']
    tags: ['v*']
  pull_request:
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build:
    name: Build and verify APK
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '21'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3

      - name: Grant execute permission for gradlew
        run: chmod +x gradlew

      - name: Verify Manifest & Run Unit Tests
        run: ./gradlew testDebugUnitTest :app:verifyMergedManifest

      - name: Build Debug APK
        run: ./gradlew :app:assembleDebug

      - name: Verify voice model in APK
        run: ./gradlew :app:verifyDebugModelAssets

      - name: Upload APK artifact
        uses: actions/upload-artifact@v4
        with:
          name: tribuna-debug-apk
          path: app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error
          retention-days: 14

  publish:
    name: Publish GitHub Release
    needs: build
    if: github.event_name == 'push' && startsWith(github.ref, 'refs/tags/v')
    runs-on: ubuntu-latest
    permissions:
      contents: write
    steps:
      - name: Download verified APK
        uses: actions/download-artifact@v4
        with:
          name: tribuna-debug-apk
          path: release-artifacts

      - name: Name APK after tag
        run: mv release-artifacts/app-debug.apk "release-artifacts/Tribuna-${GITHUB_REF_NAME}.apk"

      - name: Create GitHub Release
        uses: softprops/action-gh-release@v2
        with:
          files: release-artifacts/*.apk
          generate_release_notes: true
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
```

Mesmas versões de ações e de JDK do `release.yml` atual. A verificação explícita, depois do `assembleDebug`, não é redundante: ela deixa no log do AC5 uma etapa com o resultado da checagem. O `publish` só publica o mesmo APK que o `build` verificou, e um build reprovado não chega ao `publish` (`needs`).

## Ordem e paralelismo

Não há contratos, `align/`, `speech/`, ViewModel nem telas nesta tarefa. A ordem é: testes do `build-logic` → código do `build-logic` → git do modelo → workflow e README → verificação local → commit local. Tudo fica com o `motor-voz`, em sequência, sem paralelismo. Se a 0012 estiver construindo ao mesmo tempo, use worktree próprio (B5.4). O push (P6) é do orquestrador, depois do REVIEW.

### B1. Testes primeiro (devem falhar: o arquivo de produção ainda não existe)

1. Criar `ModelAssetsCheckTest.kt` com os casos da seção "Testes primeiro". Para os zips sintéticos, use o mesmo padrão de `NativeLibScanTest` (`TemporaryFolder`, `ZipOutputStream`). Gere conteúdo de teste pequeno (ex.: `ByteArray(64) { it.toByte() }`), com a referência criada no próprio teste (SHA-256 via `MessageDigest`). O caso do ponteiro usa o texto exato de 133 bytes de `git show 1a09e66:app/src/main/assets/model-pt/final.mdl`:
   ```
   version https://git-lfs.github.com/spec/v1
   oid sha256:3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147
   size 13549849
   ```
   (três linhas, cada uma com `\n`; `assertEquals(133, pointer.size)` no próprio teste).
2. Rodar `./gradlew -p build-logic test --tests '*ModelAssetsCheckTest'`. Esperado: **falha de compilação** (`Unresolved reference: ModelAssetsCheck`). Anexe a linha do erro ao registro da construção.

### B2. Código do build-logic

1. Criar `ModelAssetsCheck.kt` conforme o contrato acima.
2. Rodar `./gradlew -p build-logic test --tests '*ModelAssetsCheckTest'`. Esperado: todos verdes.
3. Criar `VerifyModelAssetsTask.kt` e ligá-la no `AndroidVerificationsPlugin.kt`.
4. Rodar `./gradlew -p build-logic test` (suíte inteira do build-logic, verde).

### B3. Git do modelo (na cópia principal, sem commit ainda)

1. Conferir, antes de tudo, que a cópia de trabalho é o modelo original:
   ```bash
   for f in $(git ls-files app/src/main/assets/model-pt etapa0/app/src/main/assets/model-pt); do echo "$(stat -c %s "$f") $(sha256sum "$f" | cut -c1-64) ${f#*/assets/}"; done | sort -u -k3,3
   ```
   As 15 linhas distintas têm de bater com `app/model-assets.tsv`. Se alguma diferir, **pare** e escale ao arquiteto, sem seguir.
2. Acrescentar ao fim do `.gitattributes`:
   ```
   # Modelo Vosk: binário, versionado no git normal, sem LFS e sem conversão de fim de linha (0011, D1).
   app/src/main/assets/model-pt/** binary
   etapa0/app/src/main/assets/model-pt/** binary
   ```
3. Trocar os ponteiros pelos blobs:
   ```bash
   git rm -r -q --cached app/src/main/assets/model-pt etapa0/app/src/main/assets/model-pt
   git add .gitattributes app/src/main/assets/model-pt etapa0/app/src/main/assets/model-pt
   git lfs ls-files            # esperado: saída vazia
   git diff --cached --stat    # esperado: só .gitattributes e arquivos de model-pt/
   for f in $(git ls-files app/src/main/assets/model-pt); do echo "$(git cat-file -s ":$f") $f"; done   # 15 tamanhos da referência
   ```
4. Gravar `app/model-assets.tsv` com o texto exato e conferir:
   ```bash
   grep -v '^#' app/model-assets.tsv | while IFS=$'\t' read p s h; do f=app/src/main/assets/$p; [ "$(stat -c %s "$f")" = "$s" ] && [ "$(sha256sum "$f" | cut -c1-64)" = "$h" ] && echo "ok $p" || echo "DIFERENTE $p"; done
   ```
   Esperado: 15 linhas `ok`.
5. **Não rode `git add --renormalize .` na cópia principal.** Ele implica `-u` e poria no stage arquivos de outras tarefas. A prova do AC1 é a V3, num clone descartável. Lá, o `etapa0/gradlew.bat` aparece como modificado (incoerência anterior, R5, OPR-078). Nunca comite um `.bat` convertido para LF.

### B4. Workflow e README

1. `git rm .github/workflows/release.yml` e criar `.github/workflows/android.yml` com o texto exato acima.
2. `README.md`: acrescentar a seção "Clonar e compilar" com quatro itens:
   - o modelo vem no `git clone`, sem `git-lfs`;
   - criar `local.properties` com `sdk.dir=<caminho do SDK>` ou definir `ANDROID_HOME`;
   - `./gradlew :app:assembleDebug`;
   - `./gradlew :app:verifyDebugModelAssets` confere o modelo no APK.

### B5. Verificação local e commit local

1. Rodar os comandos da seção "Verificação" (V1–V4) e anexar a saída ao registro da construção.
2. Commit local **com caminhos explícitos**, nunca `git add -A` nem `git commit -a`:
   ```bash
   git add .gitattributes app/model-assets.tsv app/src/main/assets/model-pt etapa0/app/src/main/assets/model-pt \
     build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/ModelAssetsCheck.kt \
     build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/VerifyModelAssetsTask.kt \
     build-logic/src/main/kotlin/io/github/gigioderico/tribuna/buildlogic/AndroidVerificationsPlugin.kt \
     build-logic/src/test/kotlin/io/github/gigioderico/tribuna/buildlogic/ModelAssetsCheckTest.kt \
     .github/workflows/android.yml README.md
   git status --porcelain   # conferir: nada de registers/, .claude/, work/0012-*, etapa0/gradlew.bat no stage
   git commit -m "fix(build): modelo Vosk no git normal e verificação do modelo no APK (TRD §Instalação do modelo; §Qualidade de código; OPR-065)"
   ```
   O `release.yml` já está no stage desde o B4.1 (`git rm`). Para o rastro do processo, os artefatos de `work/0011-apk-github-modelo/` entram num commit separado do orquestrador.
3. **Não fazer push.** O push é do orquestrador, depois do REVIEW APROVADO e da conferência `git log --oneline origin/main..HEAD` (P6).
4. Se a 0012 estiver construindo ao mesmo tempo na cópia principal, o BUILD da 0011 pode rodar num worktree próprio. Cuidado: um worktree criado a partir do HEAD atual traz os 6 ponteiros de 133 B. Nesse caso, o B3 copia os arquivos reais da cópia principal (`cp -r <principal>/app/src/main/assets/model-pt/. app/src/main/assets/model-pt/`, e o mesmo para `etapa0/`) antes do `git rm --cached`. O B3.1 (hash contra a referência) é o que pega o erro.

## Testes primeiro

Estes casos ficam em `build-logic/src/test/kotlin/io/github/gigioderico/tribuna/buildlogic/ModelAssetsCheckTest.kt`. Todos devem existir e falhar antes do código (B1):

- [ ] `todosOsArquivosConferem_semProblemas`: zip com `assets/model-pt/a`, `assets/model-pt/ivector/b` e a referência certa. Esperado: lista vazia.
- [ ] `ponteiroLfs_citaArquivoTamanhoEncontradoEEsperado`: `assets/model-pt/final.mdl` com o ponteiro real de 133 bytes, e a referência `final.mdl 13549849 3e10…f147`. Esperado: exatamente 1 problema, contendo `final.mdl`, `133` e `13549849`.
- [ ] `arquivoFaltando_reprova`: a referência lista `model-pt/README` e o zip não tem esse arquivo. Esperado: o problema cita `README`.
- [ ] `tamanhoDiferente_reprova`: o conteúdo tem 1 byte a menos que o da referência. A mensagem cita os dois tamanhos.
- [ ] `mesmoTamanhoHashDiferente_reprova`: o mesmo tamanho com um byte trocado. A mensagem cita `sha256`.
- [ ] `arquivoForaDaReferencia_reprova`: o zip tem `assets/model-pt/extra.bin`, que não está na referência.
- [ ] `apkSemModelo_reprovaTodos`: zip só com `classes.dex`. Esperado: 1 problema de falta por entrada da referência.
- [ ] `arquivosForaDeModelPt_ignorados`: `assets/outro.txt` e `res/x` não geram problema.
- [ ] `parseReference_ignoraComentariosELinhasVazias`.
- [ ] `parseReference_rejeitaLinhaMalformada`: duas colunas, tamanho não numérico, SHA com 63 caracteres e caminho repetido. Cada caso lança `IllegalArgumentException` e a mensagem cita o número da linha.
- [ ] `parseReference_rejeitaReferenciaVazia`.
- [ ] `referenciaDoApp_temOs15ArquivosDoSpec`: lê `../app/model-assets.tsv`, relativo ao diretório do projeto `build-logic`; se o diretório de trabalho do teste não for esse, use `System.getProperty("user.dir")`. Confere os 6 tamanhos da tabela do spec (`final.mdl` 13549849, `Gr.fst` 16007119, `HCLr.fst` 15510922, `README` 29, `disambig_tid.int` 54, `ivector/final.dubm` 168048) e o total de 15 entradas. Esse teste trava a referência contra edição errada (Q3).

Q2 (o teste novo fica vermelho contra uma quebra de propósito): na prova ponta a ponta do AC3(b), a tarefa real reprova um APK com ponteiro. No REVIEW, o revisor pode comentar a conferência de tamanho em `ModelAssetsCheck` e ver `ponteiroLfs_…` e `tamanhoDiferente_…` ficarem vermelhos.

## Privacidade (primeira camada)

- **Caminho do texto:** nenhum. A tarefa não toca código do app, ViewModel, DataStore nem log. O texto do discurso não passa por nenhum caminho novo.
- **Caminho do áudio:** nenhum caminho novo. O modelo é dado estático do repositório, e a captura e o `Recognizer` não mudam.
- **O que a verificação lê:** só o APK gerado e `app/model-assets.tsv`. O log da tarefa mostra nomes de arquivo, tamanhos e hashes do modelo público `vosk-model-small-pt-0.3`, sem dado de usuário.
- **CI:** o artefato do run é o APK debug, o mesmo conteúdo da Release v0.1.1. Ele não contém texto de discurso nem gravação. `permissions: contents: read` no job de build. `contents: write` só no `publish`, que exige tag.
- **Dependências novas e permissões que trazem:** nenhuma dependência Gradle nova. No CI entram `actions/upload-artifact@v4` e `actions/download-artifact@v4`, ações oficiais do GitHub que rodam no runner e não entram no APK. O manifesto não muda, e `:app:verifyMergedManifest` continua no CI e no `assembleDebug`.
- **Q6 aplicada:** nada novo persiste, loga ou envia texto ou áudio. A regra 1 (sem rede) se mantém, porque o modelo vai dentro do APK e o app não baixa nada. As regras 2 e 3 não são tocadas. Por isso não há CIA.

## Verificação

Os comandos rodam a partir da raiz do repositório, em bash (Git Bash no Windows). `$S` é um diretório descartável, por exemplo o scratchpad da sessão. Cada AC tem dono e momento.

**V1, build-logic (BUILD):**

```bash
./gradlew -p build-logic test --tests '*ModelAssetsCheckTest'
```
Sucesso: todos os casos da lista acima verdes.

**V2, AC9 e AC3(a) (BUILD, depois o QA repete):**

```bash
./gradlew testDebugUnitTest lint ktlintCheck :app:verifyMergedManifest
./gradlew :app:assembleDebug :app:verifyDebugModelAssets
./gradlew :app:assembleRelease && stat -c %s app/build/outputs/apk/release/app-release.apk
```
Sucesso:
- todos com `BUILD SUCCESSFUL`;
- o log contém `verifyDebugModelAssets: app-debug.apk OK, 15 arquivos`;
- o `assembleRelease` também roda `verifyReleaseModelAssets` com OK;
- o APK de release tem menos de 83886080 bytes (80 MB). Hoje tem 74347762.

**V3, AC1 (BUILD, depois do commit local; o QA repete no commit final):**

`git add --renormalize` implica `-u`, então pôr no stage todo arquivo rastreado modificado da cópia principal (`registers/`, memória do analista). Rode em clone descartável do commit local, nunca na cópia principal:

```bash
D="$S/ac1-$(date +%s)"   # diretório novo a cada execução; não apague nada
git clone -q . "$D" && cd "$D"
git add --renormalize . && git status --porcelain
echo "linhas de model-pt: $(git status --porcelain | grep -c 'assets/model-pt')"
echo "lfs em model-pt: $(git lfs ls-files | grep -c model-pt)"
```
Sucesso: `linhas de model-pt: 0` e `lfs em model-pt: 0`. A única outra linha admitida é `M  etapa0/gradlew.bat` (R5, OPR-078).

**V4, AC3(b), prova negativa ponta a ponta (BUILD, depois o QA repete):**

```bash
export ANDROID_HOME=<caminho do SDK>   # o mesmo de sdk.dir; peça ao orquestrador se não souber
D="$S/neg-$(date +%s)"   # diretório novo a cada execução; não apague nada
git clone -q . "$D" && cd "$D"
git show 1a09e66:app/src/main/assets/model-pt/final.mdl > app/src/main/assets/model-pt/final.mdl
stat -c %s app/src/main/assets/model-pt/final.mdl            # 133
./gradlew :app:verifyDebugModelAssets; echo "codigo=$?"
```
Sucesso: `codigo=` diferente de 0, e a mensagem contém `final.mdl`, `133` e `13549849`. Antes de trocar o arquivo, o mesmo comando no clone termina com `codigo=0`. O caminho do SDK vem por `ANDROID_HOME`, como documentado no README. Não leia nem exiba `local.properties`: a leitura é negada pela política.

**V5, AC2 (QA, depois do push):**

```bash
cd "$S" && git clone https://github.com/GigioDerico/tribuna.git clone-novo && cd clone-novo
for f in $(git ls-files app/src/main/assets/model-pt); do printf '%s %s %s\n' "$(stat -c %s "$f")" "$(head -c 23 "$f" | tr -d '\0')" "$f"; done
export ANDROID_HOME=<caminho do SDK>; ./gradlew :app:assembleDebug
unzip -lv app/build/outputs/apk/debug/app-debug.apk 'assets/model-pt/*'
```
Sucesso:
- os 15 tamanhos batem com a referência, e nenhuma linha mostra `version https://git-lfs`;
- o build termina com sucesso;
- o `unzip -lv` lista os 15 arquivos com o tamanho descomprimido da referência.

`git-lfs` instalado não interfere: o repositório não tem regra `filter=lfs`.

**V6, AC4 (QA, por leitura):** no `android.yml`, `Verify voice model in APK` vem depois de `Build Debug APK` e antes de `Upload APK artifact`. O `publish` tem `needs: build`, e é o único job com `softprops/action-gh-release`.

**V7, AC5 e AC6 (QA, depois do push do orquestrador):**

```bash
gh release list -R GigioDerico/tribuna            # antes: v0.1.1, v0.1.0
gh run list -R GigioDerico/tribuna --workflow android.yml --branch main --limit 1
gh run view <id> -R GigioDerico/tribuna --log | grep -E 'verifyDebugModelAssets'
gh run view <id> -R GigioDerico/tribuna           # job build success; job publish skipped
gh run download <id> -R GigioDerico/tribuna -n tribuna-debug-apk -D "$S/ci"
unzip -lv "$S/ci/app-debug.apk" 'assets/model-pt/*'
gh release list -R GigioDerico/tribuna            # depois: idêntica
```
Sucesso:
- vale o run do **último commit enviado ao GitHub** pela tarefa, porque o commit de `work/` e o do `test_result.md` também disparam o `android.yml`. O `test_result.md` cita o id e o hash do run. Esse run está verde e todas as etapas do job `build` terminam em sucesso. O `publish` aparece como `skipped`, o que é esperado fora de tag;
- o log contém `verifyDebugModelAssets: app-debug.apk OK`;
- o APK do artefato tem os 15 tamanhos da referência;
- a lista de Releases fica igual. O `gh` já está instalado e autenticado, então não cai no portão 6.

**V8, AC7, AC8 e AC8b (QA, com aparelho):**

- **AC7.**
  ```bash
  adb uninstall io.github.gigioderico.tribuna.debug
  adb install "$S/ci/app-debug.apk"
  ```
  Concluir a preparação e ler o início de `etapa0/textos/T01` em Voz; o cursor precisa avançar 10 palavras ou mais. Depois:
  ```bash
  adb shell run-as io.github.gigioderico.tribuna.debug ls -l files/model-pt/final.mdl
  ```
  Esperado: `13549849`.
- **AC8.** Os dois APKs são gerados na mesma máquina.
  1. `git worktree add "$S/a-$(date +%s)" 1a09e66` (chame-o de `$A`), depois `(cd "$A" && ANDROID_HOME=<caminho do SDK> ./gradlew :app:assembleDebug)`. Esse commit é anterior à verificação, então o build passa com os ponteiros.
  2. `unzip -lv "$A/app/build/outputs/apk/debug/app-debug.apk" assets/model-pt/final.mdl` tem de mostrar `133`.
  3. O APK B é o `app/build/outputs/apk/debug/app-debug.apk` do commit final, na cópia principal.
  4. `adb uninstall` e `adb install` do A. Concluir a preparação. O `ls -l` acima mostra `133`.
  5. `adb install -r` do B, sem limpar dados. Ler `T01` em Voz: o cursor precisa avançar 10 palavras ou mais, e o `ls -l` mostra `13549849`.
  6. No fim, `git worktree remove "$A"`, que só remove o worktree registrado.
- **AC8b.**
  ```bash
  apksigner verify --print-certs <Tribuna-v0.1.1.apk baixado da Release>
  apksigner verify --print-certs "$S/ci/app-debug.apk"
  ```
  O `apksigner` está em `<SDK>/build-tools/36.0.0/`. Anexar as duas saídas e uma linha dizendo se o certificado é igual. É informativo e não reprova a tarefa.

Sucesso da tarefa: V1–V8 com saída anexada. A V1–V4 vai no registro da construção, e a V2–V8 no `test_result.md`.

## Riscos

- **R1. O `assemble<Variante>` dependendo de uma tarefa que consome `SingleArtifact.APK` pode dar ciclo ou aviso de dependência implícita no AGP 9.4.1.** Dependência esperada: `assembleDebug` → `verifyDebugModelAssets` → `packageDebug`. Se o Gradle acusar ciclo ou o AGP recusar, remova só a ligação com o `assemble` e anote o desvio. O CI continua barrando a publicação pela etapa explícita `Verify voice model in APK` e pelo `needs: build`, e AC3 e AC4 continuam atendidos.
- **R2. AC8: o `Model(...)` do Vosk com ponteiros pode não lançar `IOException` e derrubar o processo no código nativo.** Nesse caso, o auto-reparo do `VoskModelLoader` não roda, e quem tem a v0.1.1 ficaria sem Voz. O comportamento não foi verificado: o TRD não diz como o Kaldi reage a um `final.mdl` de 133 bytes. Se o AC8 falhar:
  - o QA devolve como achado bloqueante;
  - o OPR-070 entra na tarefa como plano B, com o `motor-voz` e teste antes do código em `ModelInstallerTest`.

  O plano B troca, em `ModelInstaller.isTreeComplete`, a regra `length() > 0` por `length() == tamanho do asset`. O tamanho do asset vem da leitura do stream de `assets.open(path)` contando bytes, só quando o `uuid` bate (uma vez por instalação). Não serve `AssetManager.openFd(path).length`, que falha em asset comprimido, e os assets do modelo estão em DEFLATE (V2 local). Isso não muda contrato do TRD (`ModelInstaller` é interno de `speech/`). Volta ao arquiteto só se o tempo de preparação passar da meta.
- **R3. O certificado de debug do runner difere do da v0.1.1 (AC8b).** Quem tem a v0.1.1 teria de desinstalar. Não reprova esta tarefa, mas pesa na decisão de publicação (portão 4) e no OPR-069.
- **R4. Cota e tamanho.** O push sobe uns 31 MiB de pack, porque os 15 blobs de `etapa0/` são os mesmos de `app/`. Não há cota de LFS nesse caminho. Se o GitHub recusar o push (não esperado: arquivos de 16 MB, abaixo de 50 MB), o orquestrador para e leva ao humano. **Não** use `git lfs migrate` nem `--force` (portão 5).
- **R5. `git add --renormalize .` marca `etapa0/gradlew.bat`.** O arquivo está guardado com CRLF, e a regra é `* text=auto eol=lf`. Não comitar. Registrado no OPR-078.
- **R6. Ganchos do git-lfs** (`pre-push` e outros) continuam instalados. Sem regra `filter=lfs`, eles não fazem nada no push. Não desinstale (`git lfs uninstall` mexe na configuração global).
- **R7. Verificação fica desatualizada se o modelo mudar.** É o comportamento desejado: trocar o modelo exige atualizar `app/model-assets.tsv`, e o teste `referenciaDoApp_temOs15ArquivosDoSpec` também. Isso é intencional (TRD §Distribuição).

## Proposta de texto para o TRD (aguarda aval humano; não bloqueia o BUILD)

Em **TRD §Qualidade de código**, acrescentar depois da linha do 16 KB:

> - Verificação do modelo de voz no APK (`verify<Variante>ModelAssets`, ligada ao `assemble<Variante>`): cada arquivo de `assets/model-pt/` com o tamanho e o SHA-256 de `app/model-assets.tsv`, nenhum ponteiro do Git LFS e nenhum arquivo fora da referência. Falha bloqueia a entrega.

Em `AGENTS.md`, §Comandos, a linha `./gradlew :app:verifyDebugModelAssets   # modelo Vosk completo no APK` também depende de aval humano, porque é arquivo de regras. O BUILD **não** edita TRD nem `AGENTS.md`. Isso fica para o orquestrador levar ao humano.

## Achados registrados (fora do escopo)

- O mojibake em `speech/` já estava registrado (OPR-075, de 2026-12-19). A varredura do PLAN achou também `data/AppSettings.kt`, `MicAudioSource.kt`, `VoskDecoders.kt` e `WavAudioSource.kt`; o dono da OPR-075 confere a lista completa.
- OPR-077: os assets do modelo vão em DEFLATE no APK; o TRD §Distribuição diz "sem compressão extra". Dono: arquiteto.
- OPR-078: `etapa0/gradlew.bat` guardado com CRLF, incoerente com `* text=auto eol=lf`. Dono: arquiteto.

---

## Registro da construção (preenchido pelo agente de construção)

**Agente:** motor-voz · **Commit(s):** <hash>

- Feito: <...>
- Testes criados: <...>
- Desvios do plano e motivo: <nenhum | ...>
- Comandos rodados e resultado: <V1–V4 com saída>

**Construção parcial (motor-voz, 2026-12-20):** feito B1, B2, B3.1/B3.2/B3.4, B4; sem commit e sem staging dos blobs (pedido do orquestrador). Detalhes, saídas V1/V2/V4 e pendências (V2 release por cache offline, V3, V5, V7, V8, staging B3.3, commit B5.2) em `registro-core.md`. Sem desvio de contrato.
