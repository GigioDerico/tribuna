# Plano — 0009-retomada-local

**Spec:** spec.md · **Aprovação:** conferida pelo orquestrador em 2026-12-04.

## Ordem de trabalho

1. Motor de voz escreve regressões no núcleo antes de mudar o código. Conferir o vermelho em `.\gradlew.bat :core:test --tests '*Retomada*'`, ajustando o filtro ao nome final da suíte. Usar amostras de etapa0/textos e as convenções existentes de fixtures.
2. Em Aligner.kt, limitar o acompanhamento automático à distância curta já documentada. Usar o marcador existente Token.sentenceStart para identificar a frase ativa. Após falha, permitir recuperação local com a palavra mais recente, limiar curto existente e rejeição de ambiguidade. Não aceitar candidato em outra frase nesse estado. Preservar acompanhamento com evidência de continuidade entre frases, recuos limitados e reposicionamento. Evitar selecionar o próprio cursor como uma recuperação que permita salto subsequente. Manter as assinaturas e os tipos públicos.
3. Testar pelo ViewModel com FakeSpeechEngine o resultado distante e o toque seguido de nova fala. Usar o caminho existente de reposicionamento e só alterar a integração se o teste mostrar desvio necessário. Cobrir a construção do cursor a partir de lotes de fala.
4. Atualizar PRD e TRD com a semântica aprovada. Atualizar testes legados que hoje exigem saltos longos, mantendo cobertura de regras ainda aplicáveis. Manter a Etapa 0 histórica.
5. Revisão independente e QA independente, com resultados anexados nesta pasta.

## Verificação

- AC1–AC3: `.\gradlew.bat :core:test`, incluindo os perfis de sensibilidade, reconhecimento ambíguo, fronteiras de frase, fim do roteiro e recuo.
- AC1 e AC4: `.\gradlew.bat testDebugUnitTest` com FakeSpeechEngine. Em aparelho, repetir o fluxo em voz, improvisar e retomar pelo toque.
- Entrega: `.\gradlew.bat testDebugUnitTest lint ktlintCheck verifyMergedManifest`. QA executa `.\gradlew.bat connectedDebugAndroidTest` quando houver aparelho ou emulador disponível.

## Privacidade

O alinhador usa os tokens e a fala em memória. O áudio passa pelo reconhecedor existente. O plano não introduz armazenamento, logs, exportação, dependências ou permissões. Verificar Q1, Q4, Q5 e Q6 na revisão.

## Registro da construção do núcleo

- `core/src/main/.../Aligner.kt` limita a avaliação ao entorno do cursor e restringe a retomada à frase atual. Um avanço que ultrapassa o ponto já confirmado em mais de um token exige correspondência forte e inequívoca.
- Uma palavra isolada pode retomar quando sua forma completa é exata, distinta, única na janela e está além de `highWater`. Esse limite evita o recuo falso de 46 para 43 ao ouvir “para” no improviso do T04. Uma sequência exata e inequívoca de pelo menos quatro palavras pode confirmar o cursor atual sem movê-lo, preservando a continuidade depois de reler a frase.
- Os testes de regressão do núcleo ficaram vermelhos antes da implementação, incluindo 3 falhas em 4 casos na primeira rodada. O teste com parâmetros do app reproduziu avanço indevido nos trechos de palavras comuns do T01, e o caso L30 confirmou retomada ambígua entre duas frases. As trajetórias que dependiam do salto automático passaram a testar parada e retomada por toque.
- `.\gradlew.bat --offline '-Pkotlin.compiler.execution.strategy=in-process' :core:test :core:ktlintCheck` terminou em `BUILD SUCCESSFUL`, com 126 testes de núcleo, zero falhas, erros ou ignorados.

## Registro de construção

- A integração passou a alinhar cada palavra confirmada em ordem, com uma publicação por lote, após o teste de dez palavras mostrar perda de acompanhamento com a janela curta.
- O teste de integração com FakeSpeechEngine reproduziu o salto de 3 para 63 na implementação anterior. A revisão encontrou outro caso, de 14 para 17 no T01, quando o trecho distante começava por palavras comuns. Ambos passaram a ter regressão.
- A fronteira de frase reutiliza a classificação do Tokenizer, incluindo os limites existentes para abreviações (OPR-060).
