---
name: retomada-continua-decisoes
description: Escopo da retomada por voz fixado na 0010 (cruza frases até W, revoga a regra "mesma frase" da 0009), limite de salto indevido e o que conta como fim de leitura
metadata:
  type: project
---

Em 2026-12-19 o usuário aprovou revogar a retomada só na mesma frase (0009). Spec em work/0010-retomada-continua/spec.md:

- A retomada cruza frases e procura até W, só com sequência clara e única; palavra isolada deixa de retomar.
- Salto indevido: piso são os números do protótipo; piorar exige decisão humana. A meta "zero saltos errados" do PRD vale para leitura real, não para os casos alheios.
- "Duas palavras não comuns" na busca até W é PROVISÓRIO, com fonte no protótipo; calibrar com voz humana.
- Fim de leitura = cursor no último token. Iniciar depois do fim recomeça do zero; leitura interrompida volta à mesma palavra.

**Why:** com a regra da 0009 o teste real do usuário travou, e só 1 de 30 leituras reproduzidas chegou ao fim; antes dela, o texto saltava para o fim do discurso. As duas falhas limitam a regra pelos dois lados.
**How to apply:** em qualquer mudança no alinhador, medir leitura e fala alheia juntas, com os parâmetros de `resolveSensitivityParams` (não `AlignPresets`) e palavra por palavra. Ver [[align-interpretacoes]] e [[feedback-parametros-provisorios]].
