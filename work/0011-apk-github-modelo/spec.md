# Spec — 0011-apk-github-modelo

**Autor:** analista · **Data:** 2026-12-19 · **Aprovação:** automática, pendente de conferência

## O que e por quê

O APK publicado no GitHub (`Tribuna-v0.1.1.apk`) não traz o modelo de voz. Seis arquivos de `app/src/main/assets/model-pt/` estão no repositório como ponteiros do Git LFS, e nem `.gitattributes` nem o workflow os resolvem. Com esse APK o modo Voz não funciona (OPR-065, severidade Alta). A tarefa faz três coisas: o próximo APK gerado pelo CI sai com o modelo completo, o CI recusa um APK sem ele, e um clone novo compila o app com o modelo real. Achados e decisões estão em `brainstorm.md`.

## Requisitos atendidos

- PRD: Voz com modelo `vosk-model-small-pt-0.3` empacotado em assets (PRD §Stack/Voz); preparação do modelo na primeira vez (PRD §Telas, tela 1b); Tamanho, APK/AAB abaixo de 80 MB com o modelo (PRD §Metas).
- TRD: Motor de voz §Instalação do modelo (1–4); §Distribuição ("o modelo fica em assets"); §Metas, Tamanho (AAB abaixo de 80 MB, Fixa); §Qualidade de código (verificações como tarefa do build).

Não há requisito novo; a tarefa restaura o que PRD e TRD já pressupõem.

## Referência de tamanhos

Tamanhos reais declarados nos ponteiros LFS (verdade conhecida hoje):

| Asset | Bytes |
|---|---|
| `model-pt/final.mdl` | 13549849 |
| `model-pt/Gr.fst` | 16007119 |
| `model-pt/HCLr.fst` | 15510922 |
| `model-pt/README` | 29 |
| `model-pt/disambig_tid.int` | 54 |
| `model-pt/ivector/final.dubm` | 168048 |

O arquiteto completa a lista com os outros nove arquivos da pasta, medidos da cópia de trabalho local (que está correta), e a versiona como referência da checagem. A forma (arquivo, constante, hash junto) fica com ele.

## Critérios de aceite

- [ ] **AC1 — repositório coerente.** No commit final, na cópia de trabalho principal, `git add --renormalize . && git status --porcelain` não lista nenhum arquivo de `app/src/main/assets/model-pt/`. Índice, HEAD e `.gitattributes` concordam, e um commit futuro não troca ponteiro por binário (nem o contrário) por acidente. A prova de conteúdo fica com o AC2 e o AC6.
- [ ] **AC2 — clone novo.** Num diretório vazio, `git clone https://github.com/GigioDerico/tribuna.git`, seguido no máximo dos passos documentados no `README.md` (por exemplo, `git lfs pull`), deixa os 15 arquivos com os tamanhos da referência (`ls -l` ou `stat`) e nenhum deles começa com `version https://git-lfs`. Depois, `./gradlew :app:assembleDebug` termina com sucesso e `unzip -lv app/build/outputs/apk/debug/app-debug.apk 'assets/model-pt/*'` mostra os 15 arquivos com o tamanho descomprimido da referência.
- [ ] **AC3 — checagem recusa modelo quebrado.** Existe uma verificação, rodável por comando na máquina e no CI, que lê o APK gerado e falha se algum arquivo de `assets/model-pt/` faltar, tiver tamanho diferente da referência ou começar com `version https://git-lfs`. Prova em dois sentidos: (a) com o modelo correto, o comando termina com código 0; (b) com `final.mdl` trocado pelo ponteiro de 133 bytes (numa cópia descartável), o comando termina com código diferente de 0 e a mensagem cita `final.mdl`, o tamanho encontrado (133) e o esperado (13549849).
- [ ] **AC4 — checagem barra a publicação.** Em `.github/workflows/`, a verificação do AC3 roda depois do build do APK e antes de qualquer etapa que crie Release ou suba o APK. Prova por leitura do YAML (ordem das etapas) e pelo AC5. Um teste que altere o CI para falhar de propósito é opcional, nunca contra o Release real.
- [ ] **AC5 — CI sem publicar.** Existe um caminho do workflow (push, pull request ou disparo manual) que compila, roda a verificação do AC3 e guarda o APK como artefato do run **sem** criar Release. Um run desse caminho no commit final da tarefa fica verde, com todas as etapas em sucesso; a etapa da verificação aparece no log com o resultado da checagem, e a lista de Releases é a mesma de antes do run. Prova por `gh run view <id>` e `gh release list`, ou, sem `gh` (instalar cai no portão 6), pelo endereço da página do run (etapas verdes, artefato listado) e da página de Releases, anexado ao `test_result.md`.
- [ ] **AC6 — artefato do CI tem o modelo.** No APK baixado do artefato do run do AC5 (`gh run download <id>` ou download pela página do run), `unzip -lv <apk> 'assets/model-pt/*'` mostra os 15 arquivos com os tamanhos da referência.
- [ ] **AC7 — Voz funciona no aparelho com instalação limpa.** Instalar o APK do AC6 num aparelho sem o app (`adb install`), concluir a preparação do modelo e ler o começo do `etapa0/textos/T01` no modo Voz: o cursor avança pelo menos 10 palavras. `adb shell run-as io.github.gigioderico.tribuna.debug ls -l files/model-pt/final.mdl` mostra 13549849 bytes. O APK do CI é o debug, com `applicationIdSuffix = ".debug"`, igual à v0.1.1.
- [ ] **AC8 — atualização sobre um modelo quebrado já instalado.** Dois APKs debug, gerados na mesma máquina e com a mesma chave de debug:
  - (A) um APK de um checkout limpo do commit `1a09e66`, com os ponteiros; antes de seguir, `unzip -lv` mostra `assets/model-pt/final.mdl` com 133 bytes;
  - (B) um APK do commit final da tarefa.

  Instalar o A, concluir a preparação do modelo e conferir que `adb shell run-as io.github.gigioderico.tribuna.debug ls -l files/model-pt/final.mdl` mostra 133 bytes. Depois, instalar o B por cima (`adb install -r`), sem desinstalar nem limpar dados, e iniciar uma leitura no modo Voz com o `T01`. O cursor avança pelo menos 10 palavras, e o mesmo `ls -l` mostra 13549849 bytes. Se falhar, o caso volta ao arquiteto como achado bloqueante desta tarefa (OPR-070), porque quem instalou a v0.1.1 continuaria sem Voz.
- [ ] **AC8b — registro da assinatura (informativo, não reprova a tarefa).** `apksigner verify --print-certs` no `Tribuna-v0.1.1.apk` publicado e no APK do AC6, com as duas saídas anexadas ao `test_result.md`, e uma linha dizendo se o certificado é o mesmo. Se for diferente, quem tem a v0.1.1 não consegue atualizar sem desinstalar (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Isso alimenta a decisão de publicação (portão 4) e o OPR-069.
- [ ] **AC9 — nada regrediu.** `./gradlew testDebugUnitTest lint ktlintCheck :app:verifyMergedManifest` termina com sucesso, com a saída anexada ao `test_result.md`. O APK de release (`assembleRelease` ou `bundleRelease`) continua abaixo de 80 MB (TRD §Metas, Tamanho); anexar o tamanho em bytes.

## Restrições

- Sem reescrita de histórico nem push forçado (`git lfs migrate`, `filter-repo`, `push --force`). Se o arquiteto achar necessário, é portão humano 5.
- Nenhuma tag `v*`, nenhum Release e nenhum disparo do caminho de publicação nesta tarefa (portão humano 4).
- Se a correção exigir plano pago do GitHub (cota de banda ou armazenamento do LFS) ou instalar software fora do projeto, é portão humano 6.
- O app continua sem rede: o modelo vai dentro do APK. Baixar o modelo no app não é opção (regra inegociável 1). Baixar no CI só serve se o arquivo for conferido contra a referência do AC3.
- `align/`, contratos do TRD, manifesto e DataStore não mudam.

## Fora do escopo

- Publicar a v0.1.2 (tag e Release): fica para depois desta tarefa, com aval humano (portão 4).
- Assinatura de release no CI e troca de `app-debug.apk` por APK de release ou AAB; `lint`, `ktlintCheck` e `verify16kAlignment` no workflow (OPR-069).
- Endurecer `ModelInstaller.isTreeComplete` para conferir tamanho ou hash dos arquivos instalados (OPR-070), salvo se o AC8 falhar.
- Alinhador, telas, OPR-066 e OPR-067.
- Play Store e Play Asset Delivery.

## Mudança proposta no PRD (se houver)

Nenhuma.

## Perguntas em aberto

- Nenhuma neste momento. Viram decisão humana se o PLAN escolher reescrever histórico (portão 5) ou se o LFS exigir gasto ou instalação (portão 6). A publicação depois da tarefa é portão 4.

## Decisões deixadas ao arquiteto

- LFS corrigido (filtro e `lfs: true`) ou arquivos versionados no git normal (`brainstorm.md`, D1).
- Conferir se os seis objetos estão no servidor LFS do GitHub, com saída de comando anexada (D2). Rodar também os comandos que o analista não pôde rodar: `git ls-files -s app/src/main/assets/model-pt`, `git lfs ls-files`, `git cat-file -s HEAD:<arquivo>` para os 15 arquivos.
- Forma da verificação do AC3 (tarefa Gradle no `build-logic` ou script) e da referência de tamanhos.
