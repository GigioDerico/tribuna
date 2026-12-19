# Análise de impacto — 0010-retomada-continua

**Autor:** arquiteto · **Data:** 2026-12-19 · **Aprovação humana:** aprovado em 2026-12-19 pelo usuário. Primeiro "sim" à mudança da regra de retomada no PRD e no TRD, à correção do alinhador e aos outros três defeitos; depois "pode" à espera de 2 s antes do fim (OPR-062) e à redação do Fluxo de encerramento.

A aprovação cobre a semântica. Ela não cobre assinatura, campo novo, chave do DataStore nem manifesto, e nada disso muda aqui.

## O que muda

| Item | Hoje (`6943ef1`) | Proposto | Assinatura |
|---|---|---|---|
| `Aligner.advance` depois de uma falha (`missStreak > 0`) | Candidato até 5 tokens e na mesma frase; palavra exata isolada também retoma | Busca perto (5 tokens, *k* palavras, uma não comum) e depois até W (quatro palavras, duas não comuns), sem limite de frase e sempre com candidato forte único | Igual |
| `Aligner.advance` com candidato forte na posição atual | Só uma sequência exata de quatro palavras zera a falha | Todo candidato forte único zera a falha; o cursor não anda | Igual |
| `AlignState.score` numa falha | Maior similaridade vista nas buscas | Igual. O protótipo devolvia só a da busca perto; o plano corrige isso | Igual |
| Iniciar | Não mexe na posição | `reposition` na palavra atual, ou no início se o cursor está no último token | `ReadingEvent.Start` ganha `tokenIndex`; não é contrato do TRD |
| "Reiniciar" em `Finished` | Sem efeito | Leitura nova do início, cronômetro em zero | `PrompterUiState` e `ReadingPhase` iguais |
| `Finished` no modo Voz | Na hora em que o cursor chega ao último token | Depois de 2 s seguidos no último token, em Reading | Igual |
| Falha de `prepare()` ao iniciar | Tela parada, sem mensagem | Mensagem com duas saídas | `SpeechEngine` e `PrompterUiState` iguais |

### A falha de preparo cabe no contrato atual

A tela deriva a falha de três campos existentes: `phase == Idle`, `mode == Voice` e `micAvailable == false`. Na tela de leitura, essa combinação só ocorre quando o motor está em `Failed`:

- Falha ao abrir o microfone ou erro de captura leva a `Paused`, não a `Idle`.
- Durante o preparo, o ViewModel publica `micAvailable = true`, porque o estado é `Preparing`.
- Encerrar leva a `Idle`, mas também sai para o Editor, que não lê essa derivação.

Ela é uma propriedade de extensão (`PrompterUiState.voicePrepareFailed`), não um campo. O teste `falhaDeCapturaNaoMostraFalhaDePreparo` fixa a distinção. Se um dia a tela precisar dizer o motivo da falha, aí sim será preciso campo novo e aprovação humana.

## Por quê

- Com a regra atual, 1 de 30 leituras reproduzidas chega ao fim em cada perfil. Um erro do reconhecedor basta para o orador passar dos cinco tokens ou da frase, e o cursor fica preso (`diagnostico.md`).
- O protótipo foi rodado de novo em 2026-12-19, em cópia, palavra por palavra. A saída é idêntica a `evidencias/reproducao-cand.txt`, então o piso do spec vale como está:

| Perfil | Leituras com 98% ou mais | Maior parada | Alheio acima de 5 | Maior | Menor |
|---|---|---|---|---|---|
| Conservador | 29/30 (`T04-snr8` em 17%) | 123 eventos (24,6 s) | 0/180 | 4 | 0 |
| Normal | 30/30 | 98 eventos (19,6 s) | 14/180 | 27 | 0 |
| Ágil | 30/30 | 98 eventos (19,6 s) | 18/180 | 27 | −3 |

- A versão proposta no plano, com o `score` corrigido, dá os mesmos números.

## Busca no repositório

```bash
grep -rnE 'Aligner\(|AlignState|Move\.Recovery|sentenceStart|RECOVERY_WORDS' --include=*.kt core/src app/src etapa0
grep -rnE 'ReadingEvent\.Start|updateAlignerParams|finishReading|Finished|micAvailable|onRestart' --include=*.kt core/src app/src
grep -rnE 'retomada local|mesma frase' docs README.md AGENTS.md CLAUDE.md core/src app/src .claude/agents
```

| Arquivo | Uso | Quebra? | Teste que cobre |
|---|---|---|---|
| `core/.../align/Aligner.kt` (`recover`) | Única implementação da retomada | Muda | `AlignerRetomadaTest`, `AlignerBoundaryTest`, `ReproducaoVoskTest` (novo) |
| `core/.../align/AlignConstants.kt` | `RECOVERY_WORDS`; ganha `RECOVERY_DISTINCTIVE_WORDS` | Não | Os mesmos |
| `app/.../viewmodel/PrompterViewModel.kt` | Único chamador de `Aligner` no app | Muda | `PrompterViewModelTest`, `PrompterInicioEFimTest` (novo) |
| `app/.../viewmodel/ReadingStateMachine.kt` | `Start`, `Finish` | Muda | `ReadingStateMachineTest` |
| `app/.../ui/navigation/TribunaApp.kt` | `onRestart`; chamadas novas de falha | Muda | Compose UI no aparelho (pendente) |
| `app/.../ui/prompter/PrompterScreen.kt` | Barra "Fim do Discurso" aparecia com o cursor no último token, ainda em Reading | Muda: no modo Voz, só em `Finished` | Compose UI no aparelho (pendente) |
| `Token.sentenceStart` | O `Aligner` deixa de ler; o campo fica para Volume − e frase anterior | Não | `TokenizerTest` |
| `AlignState.score` | Nenhum leitor em `app/` ou `core/src/main` | Não | `AlignerBoundaryTest` |
| `etapa0/core`, `etapa0/app` | Cópia própria do alinhador, histórica | Não | Suítes da Etapa 0, sem alteração |

### Suítes existentes contra o protótipo

`:core:test` com `Aligner-prototipo.kt.txt` sem alteração: 127 testes, 7 falhas. `:app:testDebugUnitTest` com o mesmo protótipo: nenhuma falha.

| Teste que quebra | Saída real | Destino |
|---|---|---|
| `AlignerRetomadaTest.aposFalhaUmaPalavraDaMesmaFraseRetomaALeitura` | `expected:<67> but was:<63>` | Regra revogada (AC8). Vira `aposFalhaUmaPalavraIsoladaNaoMoveOCursor` |
| `AlignerRetomadaTest.aposFalhaOutraFraseProximaDependeDeToque` | `expected:<70> but was:<74>` | Regra revogada (AC8). Vira `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte` |
| `AlignerBoundaryTest.retomadaNaoConsideraCandidatoDistante` | esperava cursor 10, foi a 30 | Regra revogada (AC8). Vira `retomadaConsideraCandidatosAteW`, que também fixa que além de W não anda |
| `AlignerTrajectoryTest.saltoDentroDaJanelaAntigaT01_mantemOCursor` | `AssertionError` na linha 87 | **Fora da lista do AC8.** Fixa a mesma regra revogada: pulo menor que W espera toque. Vira `puloDentroDeWT01_retomaNaQuartaPalavra`. O caso além de W já está em `puloDeParagrafoT05_aguardaReposicionamento`, que continua verde sem mudança |
| `AlignerBoundaryTest.recuperacaoNaPosicaoAtualMantemAPerdaDeAlinhamento` | `expected:<2> but was:<0>` | Ajusta o teste. A regra aprovada pede só candidato forte e único; não há motivo para exigir mais quando ele é a posição atual, e o cursor não anda. Vira `recuperacaoNaPosicaoAtualConfirmaOPontoSemMoverOCursor` |
| `AlignerBoundaryTest.recuperacao_saltaParaOTokenLogoDepoisDeHighWater` | `o caso exercita a recuperação (Q3)` | Ajusta o **código**: o `score` da falha volta a ser o maior das duas buscas. Teste intacto |
| `AlignerBoundaryTest.recuperacao_limiarLongoIgualPassa` | `expected:<Stay> but was:<Recovery>` | Mesmo ajuste de código. Teste intacto |

## Efeito em outros agentes

- **motor-voz:** `core/` e os arquivos de eventos. Não toca `speech/`.
- **interface:** `viewmodel/`, `ui/` e o primeiro `strings.xml` do app. Não depende do `Aligner` novo: as suítes do app passam com os dois.
- **Etapa 0 e goldens:** nada a regenerar. Os 30 arquivos de eventos entram em `etapa0/eventos/retomada-0010/`, fora do APK.
- **OPRs:** OPR-062 se resolve aqui. OPR-060 perde o efeito, porque a frase deixa de limitar a retomada. OPR-063 continua aberto; dois testes passam a travar os valores do app dos dois lados. OPR-064 continua aberto.

## Texto proposto para o TRD

Já aplicado em `docs/TRD.md`, sem commit; entra junto com o código. Trechos:

- **Contratos, `AlignState`:** só o comentário de `missStreak` ("para a retomada").
- **Motor de voz §Alinhamento 3 e 4:** a regra das duas buscas.
- **Máquina de estados:** linha "Reiniciar" e as regras "Iniciar", "Finished", "Espera no fim", "Falha ao preparar o motor", "Cronômetro" e "Encerrar".
- **Instalação do modelo 3:** as mesmas opções quando a falha aparece ao iniciar a leitura.
- **Testes** (Alinhamento, Sessões e leitura) e **nota da Etapa 0**.

## Plano de migração

Um commit só, com PRD, TRD, código, testes e arquivos de eventos. Reverter esse commit volta à regra da 0009. Não há dado salvo a migrar.
