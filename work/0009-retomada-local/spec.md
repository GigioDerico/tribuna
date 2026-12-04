# Spec — 0009-retomada-local

**Aprovação:** humana em 2026-12-04, conferida pelo orquestrador em 2026-12-04.

Em modo Voz, segurar a posição quando a fala deixa de corresponder ao trecho lido. Evitar que um resultado distante role a tela ou encerre a leitura.

## Critérios de aceite

- AC1. Uma hipótese distante, inclusive no fim de um roteiro, mantém o cursor e a fase de leitura, mesmo quando repetida em lotes sucessivos.
- AC2. Após uma falha, uma palavra reconhecida com confiança pode retomar em até cinco tokens na mesma frase. Correspondência ambígua ou confinada a outra frase mantém o cursor.
- AC3. A leitura contínua cruza pontuação normalmente. O recuo automático permanece limitado por highWater − 3.
- AC4. Tocar na palavra desejada reposiciona a leitura e a fala posterior pode continuar a partir dela.

## Fora do escopo

Modo de velocidade constante, motor Vosk, desenho da tela, interfaces públicas e projeto experimental da Etapa 0.

## Requisitos

PRD § Motor de alinhamento e TRD § Motor de voz, Alinhamento 2–4, com mudança aprovada na análise de impacto. Sem decisões humanas pendentes.
