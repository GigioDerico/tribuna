# Análise de impacto — 0009-retomada-local

**Data:** 2026-12-04 · **Aprovação humana:** aprovada pelo usuário nesta conversa em 2026-12-04

## O que muda

O PRD § Motor de alinhamento prevê salto automático para um trecho distante após duas falhas. O TRD § Motor de voz, Alinhamento 2–4, também permite avanços dentro da janela ampla e busca de recuperação até o fim do roteiro. A proposta é preservar o acompanhamento contínuo e limitar a retomada após perda de alinhamento a palavras próximas na mesma frase. O toque continua sendo o meio de retomar em qualquer palavra escolhida.

## Evidência

O relato de teste em tribuna descreve um salto do meio do discurso até o fim. Em `Aligner.advance`, a segunda falha habilita `recover`, que examina todos os tokens depois de `highWater`, inclusive o último. Uma correspondência única com quatro palavras pode mover o cursor até lá. `searchWindow` também pode avançar até a extensão do perfil de sensibilidade quando a similaridade passa o limiar longo. A tela anima a rolagem até o token do cursor. A hipótese de reconhecimento do ocorrido em tribuna é desconhecida.

## Usos e cobertura

Busca feita com `rg -n 'aligner.advance|Aligner\(|onWord|reposition|dispatchRawDelta' app/src/main core/src/main` e `rg -n 'Recovery|LongJump|recupera' core/src/test`.

| Local | Uso e efeito |
|---|---|
| `core/.../align/Aligner.kt` | Busca normal e recuperação. O comportamento de retomada muda. |
| `app/.../viewmodel/PrompterViewModel.kt` | Cria o alinhador, recebe a posição e executa o reposicionamento. Verificar a retomada e o descarte de hipóteses anteriores ao toque com FakeSpeechEngine. |
| `app/.../ui/prompter/PrompterScreen.kt`, `PromptText.kt` e `TribunaApp.kt` | Rolagem segue o cursor e o toque chama reposicionamento. Verificar a interação no aparelho. |
| `AlignerTest`, `AlignerBoundaryTest`, `AlignerTrajectoryTest`, `AlignerL30Test` | Há testes que exigem salto de parágrafo ou admitem o último token na recuperação. Atualizar as expectativas incompatíveis e preservar cobertura de ambiguidades e recuo. |
| `etapa0/` | Projeto experimental com alinhador próprio. Preservar o código e as evidências históricas. Identificar como históricos os critérios de salto da Etapa 0 no TRD. |

## Redação proposta

Na leitura por voz, se o reconhecimento perder o ponto de leitura, o cursor permanece na última posição confirmada. A recuperação automática só pode selecionar uma palavra próxima na mesma frase, dentro do limite curto já documentado de cinco tokens, com correspondência confiável e localmente inequívoca. Uma palavra reconhecida pode bastar nesse contexto. O limite inferior de `highWater − 3` continua valendo. Após recuperar a posição, a leitura contínua pode atravessar a pontuação normalmente. Um salto para outra frase após perder o ponto exige reposicionamento manual. Um resultado distante durante o acompanhamento também não pode mover o cursor por si só.

O plano deve definir a detecção dos limites de frase a partir do roteiro em memória, contemplando pontuação final, abreviações, referências e notas, e usar os limiares de confiança documentados. A mudança é de semântica do alinhamento. As assinaturas públicas, o manifesto e as chaves do DataStore permanecem os mesmos. Texto e áudio continuam sujeitos às regras de privacidade existentes.

## Migração e verificação

Depois da aprovação, preparar o spec e o plano pelos portões automáticos. Escrever primeiro regressões para correspondência no fim de um roteiro longo, correspondência próxima em outra frase após perda, ambiguidade local, recuperação na mesma frase, leitura contínua entre frases e retomada manual por toque. Atualizar PRD, TRD e implementação no mesmo commit. Executar revisão e QA independentes, com teste em aparelho e textos de `etapa0/textos/`.
