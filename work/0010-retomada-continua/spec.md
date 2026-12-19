# Spec — 0010-retomada-continua

**Autor:** analista · **Data:** 2026-12-19 · **Aprovação:** conferida pelo orquestrador em 2026-12-19. A mudança de regra no PRD e no TRD e a correção dos quatro defeitos têm aprovação humana de 2026-12-19, registrada em `diagnostico.md`.

## O que e por quê

No modo Voz, o texto para e não volta a acompanhar o orador. A regra da 0009 só permite retomar a até cinco tokens e na mesma frase; um erro do reconhecedor basta para o orador passar desse trecho. Na reprodução, só 1 de 30 leituras chega ao fim.

A retomada passa a cruzar frases e a procurar até o limite W que o app já usa, só com uma sequência clara e única. A tarefa corrige também três defeitos que deixam a leitura parada: iniciar depois do fim, "Reiniciar" na tela de fim e falha ao preparar o motor de voz.

Brainstorm dispensado: a direção já foi aprovada (`diagnostico.md`, Direção aprovada).

## Requisitos atendidos

- PRD: R1, R4, T3, D2; Motor de acompanhamento por voz §Algoritmo de alinhamento; Telas e fluxos §Fluxo de encerramento e §Estados adicionais (erro ao preparar o modelo).
- TRD: Motor de voz §Alinhamento 2 a 6 e §Instalação do modelo 3; Máquina de estados da leitura (Encerrar, Cronômetro, Sessão ativa).
- Substitui o AC2 da 0009 e restringe o AC1 dela às hipóteses além de W. Os AC3 e AC4 da 0009 continuam valendo.

## Critérios de aceite

### Condições da reprodução (valem para AC1 a AC4)

- **Entrada:** os 30 arquivos de `evidencias/eventos/` (T01 a T10; limpo, 15 dB e 8 dB).
- **Perfis:** os valores de `PrompterViewModel.resolveSensitivityParams`, que são os do app:

| Perfil | k | W | Limite curto | Limite da sequência |
|---|---|---|---|---|
| Conservador | 3 | 30 | 0,65 | 0,88 |
| Normal | 2 | 45 | 0,55 | 0,82 |
| Ágil | 2 | 60 | 0,50 | 0,78 |

- `AlignPresets`, em `core`, tem outros valores e não serve de referência aqui.
- **Modo:** igual ao do `PrompterViewModel`: `PartialReconciler`, uma chamada de `advance` por palavra confirmada e cauda de max(k, 4) palavras. No `ReplayTest` do diagnóstico, esse modo exige `PERWORD=1`; o padrão dele é por lote. O protótipo e `6943ef1` foram medidos assim (`diagnostico.md`, Método).
- **Conferência do piso:** o plano começa rodando `Aligner-prototipo.kt.txt`, sem alteração, no teste fixo. Se der os números abaixo, eles valem como estão. Se divergir, os números dessa rodada viram o piso, com a saída anexada, e o orquestrador informa a diferença ao humano.
- **Comando:** a reprodução vira teste fixo da suíte, executado por `.\gradlew.bat :core:test` e, portanto, por `testDebugUnitTest`. O teste imprime os números medidos por perfil.

### Retomada

- [ ] **AC1. Leitura chega ao fim.** Partindo do token 0, o cursor final fica em 98% ou mais de `tokens − 1`: Conservador em pelo menos 29 de 30 arquivos, Normal em 30 de 30, Ágil em 30 de 30. A única falha aceita no Conservador é `T04-snr8`. Com o `Aligner` de `6943ef1`, o mesmo teste falha (1 de 30).
- [ ] **AC2. Parada não fica mais longa que a do protótipo.** A maior sequência de eventos sem mudança do cursor, até o fim do arquivo, é de no máximo 123 eventos (24,6 s) no Conservador, sem contar `T04-snr8`, e de 98 eventos (19,6 s) no Normal e no Ágil.
- [ ] **AC3. Salto indevido limitado.** Nos 180 casos alheios por perfil, com a lista de casos do `ReplayTest`, o deslocamento é o cursor final menos o cursor depois do prefixo de quatro palavras. Resultado exigido:

| Perfil | Casos com deslocamento acima de 5 tokens | Maior deslocamento | Menor deslocamento |
|---|---|---|---|
| Conservador | 0 de 180 | até 4 | −3 ou mais |
| Normal | até 14 de 180 | até 27 | −3 ou mais |
| Ágil | até 18 de 180 | até 27 | −3 ou mais |

  Em nenhum caso alheio o cursor chega ao último token. A condição é exercida nos três perfis: o T09 a partir da metade começa a 28 tokens do fim, dentro do menor W (30).

- [ ] **AC4. Os números são piso.** Se a implementação final der resultado melhor, o teste fixa o resultado melhor. Se der pior em qualquer linha de AC1 a AC3, a tarefa não está pronta; mudar o piso exige decisão humana.
- [ ] **AC5. Cruza frase e respeita W.** Nos três perfis, depois de uma falha, uma sequência exata e única de quatro palavras, com ao menos duas não comuns, retoma em outra frase quando termina em `cursor + W`. Quando termina em `cursor + W + 1`, o cursor não se move, mesmo repetida três vezes.
- [ ] **AC6. Perto do ponto bastam k palavras.** Depois de uma falha, *k* palavras exatas e únicas, com ao menos uma não comum, terminando a até cinco tokens, retomam a leitura mesmo na frase seguinte.
- [ ] **AC7. Na dúvida, espera.** Depois de uma falha, o cursor não se move quando a mesma sequência aparece duas vezes no trecho procurado, quando só palavras comuns foram ouvidas ou quando há uma única palavra isolada. Em toda a suíte, nenhum movimento automático fica abaixo de `highWater − 3`.
- [ ] **AC8. Testes antigos preservados.** Podem mudar de expectativa só os testes que fixam a regra revogada:
  - `AlignerRetomadaTest.aposFalhaUmaPalavraDaMesmaFraseRetomaALeitura`
  - `AlignerRetomadaTest.aposFalhaOutraFraseProximaDependeDeToque`
  - `AlignerBoundaryTest.retomadaNaoConsideraCandidatoDistante`

  Qualquer outro teste alterado precisa de justificativa no `impl_plan.md`. Nenhum é apagado ou desativado sem substituto. Pela leitura do código, o protótipo também deve quebrar `recuperacaoNaPosicaoAtualMantemAPerdaDeAlinhamento` e os testes que usam `recoveryScore`; o arquiteto decide se ajusta o código ou o teste.

### Iniciar e reiniciar

Verificação por `.\gradlew.bat testDebugUnitTest`, com `FakeSpeechEngine`.

- [ ] **AC9. Iniciar depois do fim começa do início.** Ler até o último token, encerrar (Idle) e iniciar com o mesmo texto: cursor 0 e fase Reading. Ouvir as primeiras palavras do texto avança a partir do início e a fase continua Reading. "Fim" é o cursor no último token, não só a fase `Finished`, porque "Voltar ao Editor" passa por Idle.
- [ ] **AC10. Leitura interrompida volta à mesma palavra.** Encerrar com o cursor no token *n*, antes do último, e iniciar: o cursor é *n*, e a fala seguinte avança a partir de *n*, sem voltar ao início. Vale também quando um ajuste, como o tamanho da fonte, muda entre encerrar e iniciar. Hoje `updateAlignerParams` zera a posição do alinhador sem mudar o cursor da tela.
- [ ] **AC11. "Reiniciar" funciona no fim.** Em `Finished`, "Reiniciar" leva a Reading, cursor 0, cronômetro em 0 e sessão de voz com `SessionId` novo. O zero vem do TRD: o cronômetro conta até `Finished`, e reiniciar abre uma leitura nova. Um evento atrasado da sessão anterior não move o cursor. Em Paused, "Reiniciar" continua como hoje, sem zerar o cronômetro.

### Falha ao preparar o motor

- [ ] **AC12. Mensagem e saída.** Com `prepare()` falhando, tocar em Iniciar no modo Voz mostra a mensagem em português e as opções "Tentar de novo" e "Usar só o modo Constante". A fase não é Reading e o texto continua intacto. O teste de ViewModel cobre três caminhos:
  - "Tentar de novo" com o motor recuperado: Reading, sem voltar ao Editor.
  - "Tentar de novo" com nova falha: a mensagem continua visível.
  - "Usar só o modo Constante": Reading em modo Constante, sem captura nem sessão.
- [ ] **AC13. Texto da mensagem.** "Não foi possível preparar o reconhecimento de voz." As strings novas ficam em `strings.xml`, e a tela não mostra mensagem de exceção, caminho de arquivo nem texto do discurso.

### Espera antes do fim (OPR-062, incluída pelo usuário em 2026-12-19)

- [ ] **AC15. Dois segundos no último token.** No modo Voz, `Finished` só ocorre depois de o cursor ficar 2 s seguidos no último token em Reading. Com tempo virtual no teste: em 1.999 ms a fase é Reading, em 2.000 ms é `Finished`. Fala nova que mantém o cursor no último token não reinicia a contagem. Se antes disso o cursor sair do último token, por recuo automático ou toque, ou a leitura pausar, encerrar ou ir ao segundo plano, a contagem é cancelada e não encerra depois. Ao retomar com o cursor ainda no último token, a contagem recomeça do zero.

### Entrega

- [ ] **AC14.** `.\gradlew.bat testDebugUnitTest lint ktlintCheck verifyMergedManifest` termina com `BUILD SUCCESSFUL`, sem teste desativado.

## Limite tolerado de salto indevido

**Por que 5 tokens.** É a distância do avanço curto já documentada no PRD. Até aí, o orador ainda enxerga o ponto de leitura perto da linha.

**Por que até 14 e 18 casos, e até 27 tokens.** São os números do protótipo. O alinhador compara texto, não sentido: se a fala alheia contém uma sequência quase igual a um trecho único à frente, não há como distingui-la da leitura.

- Os 14 casos do Normal têm a mesma origem: o T03 a partir de 1/4. O Ágil repete esses 14 e acrescenta quatro, de 6 ou 7 tokens.
- O salto de 27 sai do token 22 e chega ao 49, logo depois de "da conversa. E a", no T03. A fala alheia traz "da conversa com a", do T01. É uma conclusão por leitura dos textos e dos arquivos de eventos, não uma medição separada.
- T04 a T08 e T10 são variações do T01. Os 14 casos são, portanto, uma coincidência repetida, e os 180 não são independentes.

**O que se ganha e o que se perde.** Os casos acima de 5 tokens caem de 53 para 0, 14 e 18 por perfil. O maior salto sobe de 11 para 27 no Normal e no Ágil. O dano é limitado por W, e tocar na palavra corrige.

**O que o limite não afrouxa.** A meta "zero saltos errados por discurso de 30 minutos" do PRD continua valendo para a leitura do roteiro real e depende do aparelho. Os casos alheios são um teste de esforço.

## Parâmetros

Nenhum valor novo. Cada número tem fonte:

| Valor | Fonte |
|---|---|
| k e limites por perfil | Tabela do PRD |
| W = 30, 45 e 60 | `resolveSensitivityParams`; não estava no PRD |
| Cinco tokens, quatro palavras, `highWater − 3` | PRD, TRD e `AlignConstants` |
| Ao menos duas palavras não comuns na busca até W | Protótipo da 0010. **PROVISÓRIO**: o TRD atual pede uma. Calibrar com voz humana no aparelho |

## Restrições para o plano

- A semântica do `Aligner` muda. O `change_impact_analysis.md` vem antes do `impl_plan.md` e cita a aprovação de 2026-12-19. PRD, TRD e código entram no mesmo commit.
- Nenhuma assinatura de contrato muda. O AC12 deve usar o que `PrompterUiState` e `SpeechEngine` já expõem. Se exigir campo novo, o arquiteto para: é portão humano 1.
- Os arquivos de eventos são transcrições de textos de teste. Para respeitar a regra inegociável 3, a cópia lida pelo teste fica sob `etapa0/`, no padrão da propriedade `tribuna.textos`, e fora do APK.
- Nenhuma transcrição, texto ou áudio vai para log, arquivo ou DataStore do app.

## Pendências que só o aparelho valida (não bloqueiam o merge)

O `qa-publicacao` registra cada item em `test_result.md` como pendente até haver aparelho. Até lá, ninguém afirma que o problema relatado está resolvido em uso real.

- [ ] Voz humana pelo microfone do aparelho, lendo o T01 do início ao fim nos três perfis. A reprodução usa voz sintética e ruído branco.
- [ ] Ruído e eco de salão, com o microfone à distância de uso.
- [ ] Improvisar por cerca de 30 s e voltar ao roteiro: o texto espera e depois retoma, sem salto errado.
- [ ] Zero saltos errados no L30.
- [ ] Latência entre fala e rolagem abaixo de 500 ms, com a busca até W no perfil Ágil.
- [ ] Fim, "Reiniciar" e "Voltar ao Editor" seguido de Iniciar, pela tela, com a rolagem voltando ao topo.
- [ ] Tela de falha do motor: mensagem legível, botões com 48 dp ou mais e as duas opções funcionando.

## Fora do escopo

- Retomar além de W ou voltar mais de três tokens sem toque.
- Trocar o motor, ligar vocabulário restrito ou recalibrar k, W e limites.
- Fim de leitura e "Reiniciar" no modo Constante, além do que AC12 pede.
- Contagem regressiva, tela de progresso da preparação e redesenho das telas.
- Código e critérios históricos de `etapa0/`, salvo os arquivos de eventos.

Achados registrados em `registers/opr_register.md`: OPR-062 (espera de 2 s ausente, agora resolvida nesta tarefa pelo AC15), OPR-063 (`AlignPresets` diferente de `resolveSensitivityParams`) e OPR-064 (`T04-snr8` parado em 17% no Conservador, que em `bbf03a2` chegava a 98%).

## Mudança proposta no PRD

### Retomada: aprovada em 2026-12-19 e já aplicada em `docs/PRD.md`

- **Algoritmo, avanço automático:** "Durante o acompanhamento contínuo, um avanço automático exige correspondência confiável a até cinco tokens e pode atravessar a pontuação."
- **Algoritmo, perda do ponto:** "Se o acompanhamento perder o ponto, o cursor fica parado até ouvir uma sequência clara e única de palavras do roteiro. A até cinco tokens, bastam *k* palavras seguidas, ao menos uma delas não comum. Mais à frente, até o alcance da retomada (W), são necessárias quatro palavras seguidas e inequívocas. A retomada pode passar para outra frase ou parágrafo." O mínimo de duas palavras não comuns fica fora do PRD por ser provisório.
- **Algoritmo, dúvida:** "Uma palavra isolada, uma sequência que aparece em mais de um lugar do trecho procurado ou um trecho além de W não movem o cursor. Nesses casos, toque na palavra que vai falar."
- **Tabela de parâmetros:** linha nova "Alcance da retomada à frente (W, em tokens)": 30, 45 e 60.
- **Testes e prompt 5:** "retomada local" vira "retomada em outra frase até W".
- **Critério de aceite do MVP:** "Falar um trecho além do alcance da retomada: o texto fica no ponto de leitura. Depois de perder o ponto, falar quatro palavras seguidas e inequívocas de um trecho próximo à frente, mesmo em outra frase, retoma o acompanhamento. Tocar uma palavra de outro parágrafo reposiciona a leitura."

### Fluxo de encerramento: aprovada pelo usuário em 2026-12-19 e já aplicada em `docs/PRD.md`

"Ao chegar ao fim do texto, o app mostra "Fim" com o tempo total e o tempo-alvo, e os botões Reiniciar e Voltar ao Editor; o texto continua intacto. Reiniciar, ou Iniciar de novo com o mesmo texto, começa do início com o cronômetro zerado. Uma leitura encerrada antes do fim recomeça na mesma palavra."

Motivo: o PRD só citava "Voltar ao Editor".

### TRD: texto para o arquiteto aplicar

- **Alinhamento 3 e 4:** trocar "retomada local" pela regra acima, em duas buscas. A primeira cobre a janela curta, com *k* palavras. A segunda vai de `max(0, cursor − 3, highWater − 3)` a `min(último token, cursor + W)`, com quatro palavras. As duas exigem o limite da sequência, o limite curto na palavra mais recente e um único candidato forte. `sentenceStart` deixa de restringir a retomada e a busca por palavra isolada sai.
- **Máquina de estados:** incluir `Finished` na tabela, com "Reiniciar": reposition(0), startCapture, beginSession e cronômetro em zero. Registrar que Iniciar com o cursor no último token começa do início.
- **Testes e nota da Etapa 0:** trocar as menções a "retomada local".

## Perguntas em aberto

Nenhuma. Em 2026-12-19 o usuário aprovou a redação do Fluxo de encerramento e a inclusão da espera de 2 s (OPR-062).
