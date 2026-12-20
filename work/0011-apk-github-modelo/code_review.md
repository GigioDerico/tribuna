**Veredito: APROVADO**

# Revisão — 0011-apk-github-modelo

**Revisor:** revisor · **Data:** 2026-12-20 · **Base do diff:** `62bda87` (HEAD de `main`) → cópia de trabalho não commitada (sem hash). No stage há só `D .github/workflows/release.yml`.

O veredito cobre o código, a referência, o workflow, o `.gitattributes` e o README como estão na árvore. A troca dos ponteiros pelos blobs (plano B3.3) ainda não foi feita e **não foi revisada**: ver a pré-condição P1 abaixo.

## Regras inegociáveis

| Regra | Verificado como | Resultado |
|---|---|---|
| Só `RECORD_AUDIO` no manifesto mesclado | `./gradlew --offline :app:verifyMergedManifest`: `verifyDebugMergedManifest: OK ... -> android.permission.RECORD_AUDIO` e `verifyReleaseMergedManifest: OK ... -> android.permission.RECORD_AUDIO`. Também li `app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`, que tem um único `uses-permission`, `RECORD_AUDIO`. `gradle/`, `app/build.gradle.kts` e `build-logic/build.gradle.kts` não mudaram (`git diff HEAD --stat` vazio), então não entrou dependência nova | OK |
| Texto não persiste nem vai para log | O diff não toca `app/src/main/**/*.kt`. O log da tarefa nova mostra só nome, tamanho e SHA-256 dos arquivos do modelo público | OK |
| Áudio não gravado fora de `etapa0/` | Nenhum caminho de áudio no diff | OK |
| `align/` sem Android | `align/` fora do diff | OK |
| Contratos do TRD inalterados (ou CIA aprovada) | `git diff HEAD --stat -- docs/TRD.md AGENTS.md` vazio. Nenhum contrato tocado | OK |
| `SessionId` preso ao reconhecedor | Fora do diff | N.A. |
| Cursor nunca abaixo de `highWater − 3` | Fora do diff | N.A. |
| Só Compose | Nenhum layout nem View no diff | OK |

## Spec e plano

| Critério de aceite | Implementação | Teste |
|---|---|---|
| AC1 repositório coerente | `.gitattributes:8-10`, com `binary` em `model-pt/**` de `app/` e de `etapa0/app/`. `git ls-files --eol` mostra `attr/-text` no `README`, no `mfcc.conf` e no `phones.txt`. **Os ponteiros continuam no índice**: `git lfs ls-files` lista os 21 | Não verificável antes do B3.3 e do commit (V3) |
| AC2 clone novo | README, seção "Clonar e compilar" | Depende do commit com os blobs e do push (V5) |
| AC3 checagem recusa modelo quebrado | `ModelAssetsCheck.kt`, `VerifyModelAssetsTask.kt` e `app/model-assets.tsv`. Em `AndroidVerificationsPlugin.kt:46-55`, `verify<Variante>ModelAssets` fica ligado ao `assemble<Variante>` | 12 casos em `ModelAssetsCheckTest`. (a) Rodei `:app:assembleDebug :app:verifyDebugModelAssets` e saiu `verifyDebugModelAssets: app-debug.apk OK, 15 arquivos de assets/model-pt conferidos (tamanho e sha256)`. (b) Prova minha ponta a ponta na cópia principal: troquei `final.mdl` pelo ponteiro de `1a09e66` (133 B), e o `:app:assembleDebug` deu `codigo=1` com `app-debug.apk: assets/model-pt/final.mdl é um ponteiro do Git LFS: tamanho 133, esperado 13549849`. Depois restaurei o arquivo e conferi que o SHA-256 voltou a `3e10e43e…f147` |
| AC4 checagem barra a publicação | `android.yml`: `Verify voice model in APK` vem depois de `Build Debug APK` e antes de `Upload APK artifact`. O `publish` tem `needs: build`. Além disso, o próprio `assembleDebug` já depende da verificação: o `--dry-run` mostra `packageDebug → verifyDebugMergedManifest → verifyDebugModelAssets → assembleDebug`, e no release `packageRelease → verifyReleaseModelAssets → assembleRelease` | Por leitura e por dry-run |
| AC5 CI sem publicar | O `build` roda em push de branch, PR e `workflow_dispatch`. O `publish` exige `github.event_name == 'push'` com ref `refs/tags/v*`, então o disparo manual (mesmo a partir de uma tag) e o PR não publicam | Run real pendente (V7) |
| AC6 artefato do CI tem o modelo | O `upload-artifact@v4` sobe o `app-debug.apk` verificado, com `if-no-files-found: error` | Pendente (V7) |
| AC7, AC8, AC8b | Não há código: a tarefa não toca o `ModelInstaller` | Pendentes; precisam de aparelho (V8) |
| AC9 nada regrediu | — | `ktlintCheck testDebugUnitTest --rerun-tasks`: BUILD SUCCESSFUL, 219 casos, 0 falhas. O `lint` passou junto com o `assembleDebug`. `-p build-logic test --rerun-tasks`: 39 casos (7+11+12+9), 0 falhas. O `assembleRelease` **não roda offline** (cache do `compose-group-mapping`), então o tamanho do release (<80 MB) não foi medido |

Desvios do plano: o código, a referência (15 linhas, iguais às do plano) e o `android.yml` (idêntico ao texto do plano) não têm desvio. O único desvio declarado é a V4, rodada numa cópia do working tree e não num clone, por falta de commit. É justificado, e eu repeti a prova na cópia principal. O staging dos blobs ficou de fora a pedido do orquestrador, e o `registro-core.md` deixa isso explícito.

## Testes (Q2 e Q3)

Fiz 22 quebras em `ModelAssetsCheck.kt` e em `app/model-assets.tsv`, uma por vez. Para cada uma, o script apagou `build-logic/build/test-results/test` e rodou `./gradlew --offline -p build-logic test --tests '*ModelAssetsCheckTest'`. O conteúdo original foi regravado num `finally`, e `sha1sum -c` confirmou os 10 arquivos no fim.

| Id | Quebra | Resultado | Testes que ficaram vermelhos |
|---|---|---|---|
| Q01 | ramo do ponteiro sem `size != ref.size` | VERMELHO | `ponteiroLfs_…` |
| Q01b | ramo de tamanho com `false` | VERMELHO | `tamanhoDiferente_…` |
| Q01c | tamanho desligado nos dois ramos | VERMELHO | `tamanhoDiferente_…`, `ponteiroLfs_…` |
| Q02 | sem detecção do prefixo LFS | VERMELHO | `ponteiroLfs_…` |
| Q03 | todo tamanho errado vira "ponteiro" (prefixo → `true`) | **VERDE** | — (achado 1) |
| Q04 | arquivo faltando sem problema | VERMELHO | `arquivoFaltando_…`, `apkSemModelo_…` |
| Q05 | sem conferência de SHA-256 | VERMELHO | `mesmoTamanhoHashDiferente_…` |
| Q06 | sem "não está na referência" | VERMELHO | `arquivoForaDaReferencia_…` |
| Q07 | fora da referência em qualquer pasta | VERMELHO | `arquivosForaDeModelPt_…`, `apkSemModelo_…` |
| Q08 | `known` ignorado | VERMELHO | 7 casos |
| Q09 | colunas `>= 2` | VERMELHO | `parseReference_rejeitaLinhaMalformada` |
| Q10 | aceita bytes negativo | VERMELHO | idem |
| Q11 | aceita hex maiúsculo | VERMELHO | idem |
| Q12 | aceita caminho repetido | VERMELHO | idem |
| Q13 | aceita referência vazia | VERMELHO | `parseReference_rejeitaReferenciaVazia` |
| Q14 | não ignora `#` | VERMELHO | 3 casos |
| Q15 | aceita caminho vazio | **VERDE** | — (achado 2) |
| Q16 | `head` tirado do último bloco lido | VERDE | Mutante equivalente para os testes: todo zip de teste e o ponteiro real cabem numa leitura. Não é achado |
| Q17 | número da linha −1 | VERMELHO | `parseReference_rejeitaLinhaMalformada` |
| Q18 | TSV: tamanho de `final.mdl` −1 | VERMELHO | `referenciaDoApp_temOs15ArquivosDoSpec` |
| Q19 | TSV: último hex do SHA de `final.mdl` | VERDE | Ver Q3 abaixo |
| Q20 | TSV sem a linha do `uuid` | VERMELHO | `referenciaDoApp_…` (total ≠ 15) |

- **Q3.** O `referenciaDoApp_…` trava 6 tamanhos e o total de 15 entradas, mas não trava os SHA-256 (Q19 verde). Isso não abre buraco, porque a falha é fechada: um SHA errado no TSV deixa o `assembleDebug` vermelho contra o APK real, e não verde. A verdade dos 15 SHA-256 está provada pelo `verifyDebugModelAssets OK` que eu rodei sobre o modelo local. O PLAN também mostrou que esses SHA batem com os oids dos ponteiros LFS do servidor.
- **Contagem mínima.** O log de OK cita `entries.size` (15). Num APK sem modelo, o check emite um problema por entrada da referência (`apkSemModelo_reprovaTodos`: 3 de 3). Com referência vazia, o parse lança exceção (Q13 vermelho). Sem APK, a tarefa lança `nenhum APK em <dir>`. Não há aprovação sem nada para conferir.
- **A ligação no plugin não tem teste automatizado.** Não há TestKit no `build-logic`, e o padrão é o mesmo do `verifyMergedManifest`. A prova é o `--dry-run`, mais a minha negativa ponta a ponta pelo `assembleDebug`. No CI, a etapa explícita e o `needs: build` são a segunda barreira.
- Todas as quebras foram desfeitas: `sha1sum -c` deu OK nos 10 arquivos. O `final.mdl` voltou com SHA-256 `3e10e43e…f147`, e o `assembleDebug` seguinte voltou a OK.

## Q1, Q4, Q5, Q6

- **Q1.** O `verify<Variante>ModelAssets` é consumido pelo `assemble<Variante>` e pela etapa do CI. O agregado `verifyModelAssets` não tem consumidor automático; é comando manual, previsto no plano P2. `app/model-assets.tsv` é lido pela tarefa e pelo teste. O `bundle<Variante>` **não** depende da verificação: um AAB não é conferido. O spec só cobra o APK, e AAB e assinatura estão fora do escopo (OPR-069). Registrei em OPR-080.
- **Q4.** Li o APK real: `unzip -l` lista 15 arquivos em `assets/model-pt/` com os tamanhos da referência (DEFLATE, já no OPR-077). Li também o manifesto mesclado real e o grafo de tarefas pelo `--dry-run`.
- **Q5.** A alegação "o CI recusa APK sem modelo" vale para o APK debug, que é o único que o CI gera e publica. A checagem cobre só `assets/model-pt/` (primeiro segmento das entradas); arquivos fora dessa pasta são ignorados de propósito (`arquivosForaDeModelPt_ignorados`).
- **Q6.** Nada do discurso nem do áudio passa por caminho novo.

## Workflow (`.github/workflows/android.yml`)

- `permissions: contents: read` no topo. `contents: write` aparece só no job `publish`. Não há segredo novo: só o `GITHUB_TOKEN`, que já era usado.
- As ações estão fixadas por tag maior (`checkout@v4`, `setup-java@v4`, `setup-gradle@v3`, `upload-artifact@v4`, `download-artifact@v4`, `action-gh-release@v2`). São as mesmas do `release.yml` removido, mais as duas de artefato, oficiais do GitHub. É o que o plano pediu; fixar por SHA seria endurecimento extra e não é achado desta tarefa.
- O `publish` só roda em push de tag `v*` e depende do `build`. Ele publica o mesmo APK que o `build` verificou (`download-artifact`, `mv` para `Tribuna-<tag>.apk`). Um PR, um push de branch ou um disparo manual nunca chegam ao `action-gh-release`.
- O `release.yml` foi removido por `git rm`, e o `workflow_dispatch` saiu do caminho de publicação (achado 6 do brainstorm).

## Pré-condição para o commit (não é defeito do código)

**P1.** Hoje o índice ainda tem os 21 ponteiros (`git lfs ls-files`), e o `assembleDebug` passou a depender da verificação. Se o commit levar o plugin e o workflow **sem** os blobs, todo run do CI e todo clone novo ficam vermelhos. A falha é fechada e nada vaza, mas a tarefa não entrega o AC1 nem o AC2. Antes do commit, o orquestrador confere três coisas:

1. `git lfs ls-files` sai vazio.
2. `git diff --cached --stat` lista só os arquivos do B5.2: `.gitattributes`, os dois `model-pt/`, `app/model-assets.tsv`, os 4 arquivos do `build-logic`, `android.yml`, `README.md` e a remoção do `release.yml`.
3. `git diff --cached --stat` **não** lista `registers/`, `.claude/`, `work/0012-*` nem `etapa0/gradlew.bat`.

O estado depois do B3.3 não foi revisado por mim. Hoje **nenhum blob do modelo está no stage**: `git diff --cached --name-only` só mostra `.github/workflows/release.yml`.

**Efeito colateral da minha negativa ponta a ponta.** Agora o `git status` mostra ` M app/src/main/assets/model-pt/final.mdl`. O conteúdo é o original: o SHA-256 é `3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147`, igual ao da referência e ao do backup. O que mudou foi o mtime. O git refez o hash do arquivo real e o comparou com o ponteiro de 133 B que está no índice. O B3.3 resolve isso sozinho (`git rm --cached` + `git add`). Não rode `git checkout` nesse arquivo: isso gravaria o ponteiro no lugar do modelo.

## Achados

| # | Severidade | Arquivo:linha | Achado | Evidência | O que resolve |
|---|---|---|---|---|---|
| 1 | MENOR | `build-logic/src/test/.../ModelAssetsCheckTest.kt:98` | `tamanhoDiferente_reprova` só procura `"63"` e `"64"` como substring. Uma mensagem de outro ramo também passa: o check pode rotular um arquivo truncado como "ponteiro do Git LFS" sem o teste notar. Com diagnóstico errado, o AC3 ainda reprova, então o efeito fica só na mensagem | Q03 (prefixo → `true`) ficou VERDE | Conferir a frase exata (`"tem tamanho 63, esperado 64"`) ou `assertFalse("ponteiro" in msg)`. OPR-079 |
| 2 | MENOR | `ModelAssetsCheck.kt:36` | A guarda `caminho vazio` não tem caso de teste | Q15 VERDE | Acrescentar `assertRejected("\t10\t$hash64\n", 1)`. OPR-079 |
| 3 | MENOR | `AndroidVerificationsPlugin.kt:55` | Só o `assemble<Variante>` depende da verificação. O `bundle<Variante>` (AAB) sai sem conferir o modelo | `--dry-run` do `:app:bundleRelease`: 0 linhas com `ModelAssets` | Quando o AAB entrar no CI ou na Play (OPR-069), ligar a verificação do modelo ao bundle (conferir `base/assets/model-pt/`). OPR-080 |

Nenhum achado bloqueante nem importante.

## Não verificado

- **Workflow real** (AC5, AC6): nenhum run do `android.yml` foi executado; a revisão é só por leitura. Também não sei se `setup-gradle@v3` e as ações de artefato funcionam com este repositório no runner.
- **Release e tamanho abaixo de 80 MB** (AC9): o `assembleRelease` falha offline por falta de cache (`compose-group-mapping-2.4.21.jar`). O `verifyReleaseModelAssets` só foi visto no grafo (`--dry-run`), nunca executado.
- **AC1** (renormalize num clone) e **AC2** (clone novo do GitHub): dependem do B3.3, do commit e do push.
- **AC7, AC8 e AC8b**: precisam de aparelho, de `adb` e da Release v0.1.1. Em especial, o risco R2 (Vosk com ponteiro de 133 B no `files/`) continua aberto.
- **Estado do índice depois do staging dos blobs**: ver P1.
- **ktlint do `build-logic`**: o build incluído não aplica o plugin ktlint (`Task 'ktlintCheck' not found in root project 'build-logic'`), então o estilo dos três arquivos novos foi conferido só por leitura. A situação é anterior a esta tarefa.
