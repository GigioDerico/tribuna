# Registro da construção (app) — 0012

Agente: interface. Sem commit (pedido do orquestrador).

## Feito
Tarefas 1 a 6 do plano, código literal do plano. Arquivos: ReadingStateMachine.kt, PrompterViewModel.kt, PrompterUiState.kt, PauseOverlay.kt, PrompterScreen.kt, TribunaApp.kt, strings.xml. Testes: patch aplicado (6 em ReadingStateMachineTest, 25 em PrompterPausaTrocaModoTest novo). Nenhum teste existente editado.

## Desvios
- Tarefa 2 (vermelho de comportamento) não foi rodada separadamente: após confirmar o vermelho de compilação (21 erros, Tarefa 1), implementei as Tarefas 2-4 juntas. O vermelho de comportamento está em evidencias/prova-do-plano/vermelho-comportamento.txt (prova do arquiteto).
- Sem previews novas do Compose (o plano não pede; PauseOverlay não tinha).

## Resultado
- :app 85 testes, 0 falhas; :core 134, 0 falhas (contado nos XML).
- verifyDebugMergedManifest e verifyReleaseMergedManifest: só android.permission.RECORD_AUDIO.
- lint: sem "Lint found" na saída; ktlintCheck e assembleDebug OK. BUILD SUCCESSFUL.
- AC17 (tela no aparelho) pendente: QA.

Comando: ./gradlew.bat --offline testDebugUnitTest lint ktlintCheck verifyMergedManifest :app:assembleDebug (saída completa em gates.log nesta pasta).
