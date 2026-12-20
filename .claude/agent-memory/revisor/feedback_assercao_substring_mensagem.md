---
name: assercao-substring-mensagem
description: 0011 — teste que confere mensagem por substring de dígitos ("63" in msg) aceita texto de outro ramo (ponteiro, hex de hash); quebre trocando o ramo, não só desligando
metadata:
  type: feedback
---

Na 0011 (2026-12-20), o `tamanhoDiferente_reprova` do `ModelAssetsCheckTest` conferia só `"63" in msg && "64" in msg`. A quebra "todo tamanho errado vira ponteiro do Git LFS" (Q03) ficou verde: a mensagem do outro ramo também tinha `tamanho 63, esperado 64`. Desligar o ramo (Q01b) ficou vermelho, mas só porque o hex do sha256 não continha os dois números por acaso.

**Why:** desligar a condição não basta para provar o teste. A asserção por substring aceita o diagnóstico errado e pode ficar verde por coincidência com hashes.

**How to apply:**
- Em checagens com vários ramos de mensagem (falta, ponteiro, tamanho, hash), faça também a quebra que **troca** de ramo (condição → `true`), não só a que desliga.
- Se o teste confere números como substring, peça a frase exata ou um `assertFalse` do rótulo do outro ramo.
- Em verificação de build-logic sem TestKit, a ligação no plugin só se prova por `--dry-run` mais uma negativa ponta a ponta (trocar o asset, rodar `assemble`, restaurar por cópia e conferir o hash).
- Tarefa com staging pendente (blobs fora do índice): escreva a pré-condição do commit no review, separada dos achados.

Ver [[q2-variantes-guardas-alinhador]] e [[q2-guardas-redundantes-e-arvore-suja]].
