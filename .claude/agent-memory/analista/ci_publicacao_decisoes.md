---
name: ci-publicacao-decisoes
description: Escopo de tarefas de CI/publicação no GitHub (0011): publicar = portão 4, CI precisa verificar sem publicar, modelo conferido por tamanho exato por arquivo
metadata:
  type: project
---

Decisões da 0011-apk-github-modelo (2026-12-19, OPR-065):

- Tag `v*` e Release no GitHub = publicação = portão humano 4. Spec de CI nunca exige publicar para provar critério.
- Workflow precisa de caminho que compila e verifica **sem** criar Release; o `workflow_dispatch` antigo publicava.
- Checagem do modelo Vosk no APK: tamanho exato de cada arquivo de `assets/model-pt/` contra referência versionada + recusar cabeçalho `version https://git-lfs`. Não usar limite total (esconde arquivo pequeno faltando).
- Reescrita de histórico (lfs migrate, push force) = portão 5; cota paga do LFS ou instalar `gh`/git-lfs = portão 6. Critério com `gh` precisa de prova alternativa (página do run).
- APK do CI é debug (`.debug`); critério de atualização em aparelho depende de mesma chave de assinatura — conferir com `apksigner` antes de prometer upgrade (OPR-069).
- Critério condicionado a decisão aberta do arquiteto ("se LFS… se git normal…") reprova o portão automático: escrever neutro quanto à estratégia.

**Why:** release v0.1.1 saiu sem modelo; processo exige critérios verificáveis sem portão humano.
**How to apply:** em qualquer spec que toque `.github/workflows`, release ou assets grandes.
