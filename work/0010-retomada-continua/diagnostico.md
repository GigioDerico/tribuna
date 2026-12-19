# Diagnóstico — 0010-retomada-continua

**Data:** 2026-12-19 · **Origem:** relato do usuário: a leitura por voz não acompanha a fala.
**Aprovação humana:** em 2026-12-19, nesta conversa, o usuário aprovou abrir a tarefa para mudar a regra de retomada no PRD e no TRD, corrigir o alinhador e resolver os outros três defeitos.

## Direção aprovada

A retomada pode cruzar frases e procurar mais à frente, dentro de um limite, e só anda com uma sequência clara e única de palavras. As reproduções com Vosk viram teste fixo, junto com os casos de salto indevido.

## Método

Voz sintética pt-BR (Microsoft Maria) lendo T01 a T10, sem ruído e com ruído branco a 15 dB e 8 dB. Transcrição pelo modelo de `app/src/main/assets/model-pt`, blocos de 3.200 amostras, sem vocabulário, no Vosk para Python. Cada arquivo em `evidencias/eventos/` traz um evento por linha: `P` parcial, `F` final. Reprodução por `PartialReconciler` e `Aligner`, com a mesma cauda do `PrompterViewModel` e os parâmetros de `resolveSensitivityParams`. Sem microfone, sem aparelho e sem voz humana.

Modo de reprodução: `6943ef1` e protótipo rodaram palavra por palavra (`PERWORD=1`), como o app atual; `bbf03a2` rodou por lote (`PERWORD=0`), como o app daquela versão.

"Alheio": cursor posto em 1/4 ou 1/2 do roteiro, depois eventos de outro texto. Mede movimento indevido.

## Resultados

| Versão | Perfil | Leituras com 98% ou mais | Alheio com deslocamento acima de 5 tokens | Maior deslocamento alheio |
|---|---|---|---|---|
| `bbf03a2` | Conservador | 30/30 | 0/180 | 5 |
| `bbf03a2` | Normal | 30/30 | 131/180 | 81 |
| `bbf03a2` | Ágil | 30/30 | 143/180 | 87 |
| `6943ef1` (atual) | cada um dos três | 1/30 | 53/180 | 11 |
| Protótipo | Conservador | 29/30 (T04 snr8 para em 17%) | 0/180 | 4 |
| Protótipo | Normal | 30/30 | 14/180 | 27 |
| Protótipo | Ágil | 30/30 | 18/180 | 27 |

## Defeitos

1. `Aligner.recover` exige candidato até cinco tokens à frente e na mesma frase. Um erro do reconhecedor deixa o orador passar desse trecho e o cursor fica preso.
2. Depois de chegar ao fim, voltar ao editor e iniciar de novo com o mesmo texto mantém o cursor no último token. `advanceCursor` encerra a leitura na primeira palavra ouvida. Por leitura do código.
3. "Reiniciar" na fase `Finished` não tem efeito: `ReadingStateMachine` ignora `Reposition` e `Resume` nessa fase. Por leitura do código.
4. Se `prepare()` falhar em `startReading`, a tela de leitura abre parada, sem mensagem. Por leitura do código.

## Protótipo

`evidencias/ferramentas/Aligner-prototipo.kt.txt`, só `recover` muda. Primeiro procura perto (mesma janela curta), com k palavras, candidato forte único e palavra distintiva, sem exigir a mesma frase. Depois procura até `cursor + W`, com quatro palavras, ao menos duas distintivas e candidato forte único. W já existe em `AlignParams`. O protótipo não passou pelas suítes existentes nem por revisão.
