# Brainstorm — 0011-apk-github-modelo

**Autor:** analista · **Data:** 2026-12-19 · **Origem:** OPR-065

## Intenção

O APK publicado no GitHub (`Tribuna-v0.1.1.apk`) sai sem o modelo de voz: seis arquivos de `app/src/main/assets/model-pt/` são ponteiros do Git LFS. Com esse APK o modo Voz não funciona, que é o motivo de o app existir (PRD, Voz). A tarefa garante que o próximo APK gerado pelo CI tenha o modelo inteiro, que o CI recuse um APK sem ele e que um clone novo do repositório compile o app com o modelo real.

Sucesso: um APK gerado do zero (clone novo ou CI) carrega o modelo e reconhece fala; um APK com modelo incompleto nunca chega à etapa de publicação.

Anti-objetivo: "consertar" só a máquina local (o build local já está certo) ou publicar um release novo nesta tarefa sem o aval humano.

## Achados (2026-12-19)

O ambiente desta sessão do analista não tinha shell, então `git ls-files`, `git lfs ls-files` e `git cat-file -s` não foram rodados. As provas abaixo vêm da leitura direta de arquivos. O arquiteto deve rodar esses comandos no PLAN e anexar a saída (AGENTS.md, regra de processo 8).

1. **`.gitattributes`** tem só regras de fim de linha (`* text=auto eol=lf` e extensões de texto). Não há `filter=lfs` para nenhum arquivo, e `.git/info/attributes` não existe.
2. **Checkout limpo tem ponteiros.** No worktree `.tools/worktrees/0010-interface` (checkout feito pelo git, sem o arquivo real copiado à mão), seis arquivos são ponteiros LFS de texto:

   | Arquivo | oid (sha256, início) | Tamanho real declarado (bytes) |
   |---|---|---|
   | `final.mdl` | `3e10e43e…` | 13.549.849 |
   | `Gr.fst` | `d8102393…` | 16.007.119 |
   | `HCLr.fst` | `8b45be1f…` | 15.510.922 |
   | `README` | `85353085…` | 29 |
   | `disambig_tid.int` | `ca8970bc…` | 54 |
   | `ivector/final.dubm` | `28dcdc39…` | 168.048 |

   Os outros nove (`ivector/final.ie`, `final.mat`, `global_cmvn.stats`, `online_cmvn.conf`, `splice.conf`, `mfcc.conf`, `phones.txt`, `uuid`, `word_boundary.int`) estão com conteúdo real. O worktree está em `6943ef1`, pai direto do HEAD de `main` (`1a09e66`, commit de `align`/`viewmodel`). O OPR-065 afirma o mesmo para o HEAD, e o arquiteto confirma com `git cat-file -s HEAD:app/src/main/assets/model-pt/final.mdl` (esperado hoje: 133).
3. **Cópia de trabalho principal tem os arquivos reais.** `app/src/main/assets/model-pt/final.mdl` tem 12,9 MB e nenhum arquivo da pasta tem o cabeçalho de ponteiro. Como o HEAD guarda ponteiros e não há filtro, o `git status` limpo depende do cache de stat do índice. Um `git add --renormalize`, um `touch` seguido de `git add -A` ou uma atualização do índice pode mostrar esses arquivos como modificados e levar uns 45 MB de binário ao próximo commit sem que ninguém tenha decidido isso.
4. **Objetos LFS locais.** `.git/lfs/objects/` tem 15 objetos, entre eles os seis oids da tabela acima. Os outros nove parecem ser versões LFS anteriores dos arquivos que hoje estão com conteúdo real. Os ganchos do git-lfs (`pre-push`, `post-checkout`, `post-commit`, `post-merge`) estão instalados.
5. **Servidor LFS.** `.git/config` tem `[lfs "https://github.com/GigioDerico/tribuna.git/info/lfs"] access = basic`, sinal de que o git-lfs já falou com o servidor do GitHub. Isso não prova que os seis objetos estejam lá. Fica para o arquiteto conferir (por exemplo, `git lfs ls-files` mais `git lfs fsck` e um `git lfs fetch` num clone novo).
6. **Workflow** `.github/workflows/release.yml`: `actions/checkout@v4` sem `lfs: true`; roda `testDebugUnitTest :app:verifyMergedManifest`, `:app:assembleDebug` e publica `app-debug.apk` com `softprops/action-gh-release@v2`. Dispara em tag `v*` **e** em `workflow_dispatch`. No disparo manual, `GITHUB_REF_NAME` é o nome do branch, então um teste manual do workflow também cria um Release. Não existe hoje um caminho de CI que compile e confira sem publicar.
7. **Atualização a partir da v0.1.1.** Quem instalou a v0.1.1 tem em `filesDir/model-pt` os ponteiros e o `uuid` real. O `uuid` do modelo corrigido é o mesmo, e `ModelInstaller.isTreeComplete` só confere tamanho > 0, então a instalação nova não recopia sozinha. Quem salva o caso é o `VoskModelLoader`: se `Model(...)` lança `IOException`, ele apaga a pasta e reinstala uma vez. Isso precisa ser confirmado em aparelho (critério no spec).

## Decisões

| # | Pergunta | Alternativas | Escolha | Porquê |
|---|---|---|---|---|
| D1 | Corrigir com LFS (filtro + `lfs: true`) ou versionar os arquivos normalmente? | (a) LFS; (b) git normal; (c) baixar o modelo no CI | **Fica com o arquiteto** (pedido do orquestrador). O spec fixa só o resultado. | É decisão de construção. O spec só exige o resultado e restrições: não reescrever histórico, não depender de rede no app, e não usar (c) sem checagem de integridade. Pontos para o arquiteto pesar: arquivos abaixo de 100 MB cabem no git normal (o GitHub avisa acima de 50 MB, e nenhum chega a isso); o LFS consome cota de banda do GitHub a cada build do CI, e passar da cota gratuita é gasto (portão humano 6); com o LFS, o clone novo exige git-lfs instalado. |
| D2 | Os objetos estão no servidor LFS? | Conferir agora × no PLAN | **No PLAN, pelo arquiteto**, com saída de comando anexada. | Pedido do orquestrador, e eu não tinha shell. Se faltarem, `git lfs push --all origin` é reversível e não cai em portão; reescrever histórico cai (portão 5). |
| D3 | Como o CI confere o modelo no APK? | (a) tamanho mínimo total; (b) tamanho exato de cada arquivo contra uma lista de referência versionada; (c) hash de cada arquivo | **(b)**, e também recusar qualquer asset que comece com `version https://git-lfs`. Hash (c) fica a critério do arquiteto. | O pedido fala em "tamanho menor que o esperado". O tamanho exato por arquivo pega ponteiros e truncamentos e aponta o arquivo culpado. Um limite total esconderia um arquivo pequeno faltando (`README` e `disambig_tid.int` são pequenos). A lista de referência vem dos arquivos reais já conhecidos (tabela acima, mais os nove restantes medidos pelo arquiteto). |
| D4 | Onde a checagem roda? | Só no workflow × tarefa Gradle ligada ao build também usada no CI | Tarefa ou etapa que rode no CI **antes** da etapa de publicação e que também possa rodar na máquina. O formato fica com o arquiteto. | A checagem precisa barrar a publicação e ser reproduzível por comando (AGENTS.md, regra de processo 8). |
| D5 | Como provar o CI sem publicar? | Disparo manual que publica × caminho de CI sem Release | **Exigir um caminho que compile e confira sem criar Release** (push, pull request ou disparo manual sem publicação). A publicação continua só por tag. | Hoje o `workflow_dispatch` publica, e publicar é portão humano 4. Sem esse caminho, nenhum critério de CI seria verificável sem aval humano. |
| D6 | Publicar a v0.1.2 nesta tarefa? | Sim × não | **Não.** A tarefa termina com o CI verde e o APK de artefato conferido. A tag e o Release ficam para depois, com aval humano. | Portão humano 4; o orquestrador pediu expressamente que não. |
| D7 | Corrigir assinatura debug, lint, ktlint e `verify16kAlignment` no workflow? | Entrar no escopo × registrar | **Registrar** (OPR-069). | Não é o defeito do OPR-065 e muda o que é publicado (assinatura); merece decisão própria. |
| D8 | Proteger contra commit acidental dos binários (achado 3)? | Ignorar × exigir estado coerente | O spec exige que, ao fim, o índice, o HEAD e `.gitattributes` estejam coerentes: `git status` limpo depois de `git add --renormalize .`. | Sem isso, o problema volta por acidente ou some por acidente, sem decisão registrada. |

Nenhuma pergunta cai num portão humano neste momento. Viram portão se o PLAN escolher reescrever histórico (portão 5) ou se o LFS exigir plano pago ou instalação fora do projeto (portão 6).
