---
name: retomada-continua-0010
description: Decisões e surpresas da 0010 — retomada em duas buscas até W, falha de preparo derivada sem campo novo, prepare do Vosk não pode ser cancelado, modelo é ponteiro LFS no HEAD
metadata:
  type: project
---

Decidido no PLAN da 0010 (2026-12-19), em `work/0010-retomada-continua/`:

- **Duas buscas na retomada** (perto com k palavras; até W com 4 palavras e 2 não comuns, provisório). O `score` da falha é o maior das duas, para os testes de limiar continuarem valendo.
- **Falha de preparo sem mudar contrato:** `phase == Idle && mode == Voice && !micAvailable`. Falha de captura vai a Paused, por isso não é ambígua. Mostrar o motivo da falha exigiria campo novo (portão humano 1).
- **Não cancelar `VoskEngine.prepare()`:** o cancelamento deixa o estado em `Preparing` para sempre. Usar contador de pedido (`startRequest`).
- **A retomada até W mascara bugs de posição zerada:** o teste precisa publicar uma palavra só depois do evento, senão o alinhador volta sozinho.
- **EndSession republica `micAvailable = true`**, porque o coletor de estado reage a `Capturing`.
- **Modelo no HEAD é ponteiro do Git LFS** sem filtro em `.gitattributes`: clone, worktree e CI geram APK sem modelo (OPR-065).

**Why:** a regra da 0009 prendia o cursor (1 de 30 leituras completas), e o usuário aprovou a mudança de semântica, não de contrato.

**How to apply:** APK para teste só da árvore principal, conferindo `final.mdl` com 13.549.849 bytes. Antes de propor campo em `PrompterUiState`, ver se dá para derivar. Ver [[align-decisoes-0002]], [[prova-do-plano-em-copia]], [[arquitetura-etapa0-app-0003]].
