---
name: modelo-assets-0011
description: 0011 build - verifyModelAssets no build-logic, ambiente offline sem cache de release, cuidados de cópia para prova negativa
metadata:
  type: project
---

- `ModelAssetsCheck` + `VerifyModelAssetsTask` em build-logic; `model-assets.tsv` gerado da cópia de trabalho bate com o plano.
- `:app:assembleRelease --offline` falha: faltam compose-group-mapping 2.4.21 e asm 9.9.1 no cache (`.tools/gradle_home`). Só debug dá para rodar offline; release precisa de rede.
- Prova negativa: copiar working tree por `git ls-files -co` para o scratchpad; NÃO copiar `etapa0/settings.gradle*` (sobrescreve o settings da raiz). Funcionou sem commit.
- Staging de blobs do modelo é decisão do orquestrador/humano; `.gitattributes` com `binary` já pode ficar no working tree.
