**APROVADO**

# Revisão — 0009-retomada-local

**Revisor:** revisor · **Data:** 2026-12-04 · **Base do diff:** `bbf03a2`, alterações da tarefa na árvore de trabalho.

## Regras inegociáveis

| Regra | Evidência | Resultado |
|---|---|---|
| Só `RECORD_AUDIO` | `verifyMergedManifest` terminou com `BUILD SUCCESSFUL`. A tarefa e a leitura direta dos manifestos mesclados confirmaram a permissão nas variantes debug e release. | OK |
| Texto em memória | Li o fluxo de `PrompterViewModel.advanceCursor` até `Aligner.advance` e a publicação de `PrompterUiState`. A cauda, as formas faladas e os índices de frase ficam em memória. A busca por chamadas de persistência, log e exportação no diff não encontrou caminhos novos. | OK |
| Áudio descartado | O diff recebe palavras confirmadas e não altera `SpeechEngine`, o reconhecedor ou a captura. | OK |
| Kotlin puro em `align/` | Conferi os imports novos no diff de `core`. | OK |
| Contratos | Assinaturas públicas preservadas. A semântica de retomada foi aprovada na CIA. | OK |
| Sessão do reconhecedor | O descarte por `SessionId` antecede `advanceCursor`. O teste com `FakeSpeechEngine` envia um `Final` antigo após o toque e confirma que só a sessão nova continua a leitura. | OK |
| Recuo limitado | A faixa inferior é `max(0, cursor − 3, highWater − 3)`. A recuperação também usa essa faixa e preserva `highWater` em `move`. | OK |
| Compose | O diff não introduz componentes de interface nem altera o roteamento do gesto. | OK |

## Spec e plano

| Critério | Implementação e evidência |
|---|---|
| AC1 | `Aligner.kt:44` limita o avanço a cinco tokens. `Aligner.kt:52` exige sequência forte, única e distintiva para pular tokens adiante da maior posição já lida. `AlignerRetomadaTest` exercita os dois pontos do T01 em que um lote distante fazia o cursor avançar. `PrompterViewModelTest` cobre a fase `Reading`, o contexto de leitura normal e hipóteses distantes repetidas após a perda. |
| AC2 | `Aligner.kt:132` verifica a unicidade na janela inteira antes de aceitar um candidato na frase corrente. Há testes positivos e negativos para palavra isolada, sequência repetida, outra frase, ponto atual e confirmação exata por releitura. |
| AC3 | O acompanhamento contínuo permite cruzar pontuação. As suítes do núcleo cobrem fronteiras e recuos sucessivos. Em uma sonda com os três perfis do app, 21 trajetórias literais no T01, T02, T03, T05, T09, T10 e L30 chegaram ao final. O cursor chegou ao token inicial em 1.026 de 1.029 inícios de frase intermediários no momento de sua confirmação. |
| AC4 | `PrompterViewModelTest.wordTapRestartsRecognitionAtSelectedPosition` verifica o reposicionamento, o descarte do reconhecedor antigo e o avanço três tokens a partir da palavra tocada. |

O processamento por palavra preserva o acompanhamento quando um `Final` confirma várias palavras. O ViewModel publica o cursor ao fim do lote. A regra usa as fronteiras do `Tokenizer` já compartilhadas pelos controles. A limitação com abreviações pontuadas está registrada no OPR-060.

## Q2 e Q3

- Quebrei a unicidade da retomada ao restringir os candidatos fortes à frase corrente antes de chamar `singleOrNull`. `:core:test --tests '*AlignerRetomadaTest.sequenciaIdenticaEmDuasFrasesProximasMantemOCursor'` ficou vermelho com uma falha, cursor esperado 521 e obtido 523. No L30 a mesma sequência está em 523 e 526, ambos na janela. A alteração temporária foi restaurada byte a byte.
- Após restaurar, `:core:test --tests '*AlignerRetomadaTest' assembleDebug` terminou com `BUILD SUCCESSFUL` em 24 s. O XML da suíte registra 9 testes, 0 falhas, 0 erros e 0 ignorados. O build gerou `app/build/outputs/apk/debug/app-debug.apk`.
- A cobertura inclui movimentos positivos de retomada e travessia, duas posições com hipótese distante no perfil Normal do app e nove tentativas de correspondência distante nos perfis da suíte de núcleo. Os testes negativos verificam valores concretos do cursor e, no ViewModel, da fase.

## Q1, Q4, Q5 e Q6

`sentenceStarts` traduz `Token.sentenceStart` em fronteiras consultadas por `recover`. Um índice incorreto interferiria na distinção entre a frase corrente e a vizinha. `highWater` é preservado durante todos os movimentos automáticos e limita os recuos seguintes. Confirmei os artefatos mesclados de debug e release e a saída do teste mutado. O caminho revisado termina em memória e na interface. A evidência de voz usa palavras simuladas e não mede reconhecimento, latência ou resposta do gesto em aparelho.

## Achados

| Severidade | Local | Evidência e destino |
|---|---|---|
| Menor | `Tokenizer.kt:230` | Um ponto em abreviação é interpretado como limite, o que pode exigir toque para retomar após uma abreviação no meio da frase. Nenhuma das amostras da tarefa cobre abreviações convencionais. OPR-060, arquiteto. |
| Menor | `Aligner.kt:52` | O prefixo de uma fala distante pode coincidir exatamente com a sequência imediatamente seguinte. No T01, ouvir `o que realmente queria dizer` no cursor 113 avançou até 115, pela continuação local exata `o que`, e parou no restante do lote. A origem dessas duas palavras não é distinguível pelo trecho coincidente. OPR-061, motor-voz. |

## Pendente

Validação em aparelho da leitura com Vosk, improviso e toque na palavra. O ADB não enumerou dispositivo. Nenhuma decisão humana pendente para a revisão estática.
