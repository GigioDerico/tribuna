# Registro — repasse do BUILD (:app), achados 2 e 3 do code_review

Só teste novo em `app/src/test/kotlin/io/github/gigioderico/tribuna/viewmodel/PrompterInicioEFimTest.kt`. Produção intocada na árvore principal. Sem commit.

## Testes novos (4)

| Teste | Guarda | Achado |
|---|---|---|
| `reiniciarNoFim_parciaisAtrasadosDaSessaoAntigaNaoMovemOCursor` (4 parciais crescentes da sessão antiga depois de Reiniciar; cursor 0; leitura nova ainda anda) | filtro de sessão do `Partial` (`PrompterViewModel.kt:259`) | 2, AC11 |
| `reiniciarNoFim_erroDaSessaoAntigaNaoPausaALeitura` (Error antigo: segue Reading; Error da sessão nova: Paused) | filtro de sessão do `Error` (`:277`) | 3, OPR-068 |
| `trocarSensibilidadeComALeituraEmCurso_valeParaAProximaFala` (Conservador k=3: 2 palavras ficam em 0; a terceira leva a 2; Normal k=2 andaria para 1) | `rebuildAligner()` do coletor (`:51`) | 3, OPR-068 |
| `fim_naoEncerraNoModoConstante` (Constante, `reposition(ULTIMO)`, 10 s: segue Reading) | `state.mode == ScrollMode.Voice` em `manageFinish` (`:309`) | 3, OPR-068 |

## Prova de utilidade (cópia `scratchpad/fixB`, sem .git, .tools, build, local.properties)

Ambiente do impl_plan, `--offline`, `:app:testDebugUnitTest`. Um único teste vermelho por quebra, o esperado:

| Quebra | Resultado | Teste vermelho |
|---|---|---|
| base (cópia, com os 4 novos) | 54 testes, 0 falhas, `:app:ktlintCheck` verde | — |
| M1: linha 259 sem `if (event.session != activeSessionId) return` | 54 testes, 1 falha | `reiniciarNoFim_parciaisAtrasados...` |
| M2: linha 277 `if (true)` no Error | 54 testes, 1 falha | `reiniciarNoFim_erroDaSessaoAntiga...` |
| M3: linha 51 sem `rebuildAligner()` | 54 testes, 1 falha | `trocarSensibilidadeComALeituraEmCurso...` |
| M4: `manageFinish` sem `state.mode == ScrollMode.Voice` | 54 testes, 1 falha | `fim_naoEncerraNoModoConstante` |
| restaurado (`cmp` com o original igual) | `./gradlew.bat --offline :app:testDebugUnitTest :app:ktlintCheck --rerun-tasks`: BUILD SUCCESSFUL, 54 testes (50 + 4), 0 falhas, ktlint verde | — |

Logs: `scratchpad/fixB-base.log`, `fixB-M1.log` a `fixB-M4.log`, `fixB-final.log`. O teste na cópia é idêntico ao da árvore principal (`cmp`).

## Notas

- Nenhum desvio do plano. Nenhum arquivo de produção alterado.
- O classificador do auto mode negou comandos com `rm -rf`; não os repeti. O `--rerun-tasks` e o gradle limpam os XML de resultado, então não foi preciso apagar.
- Pendente (fora do pedido): R6 de teste do `:core` (achado 1) e OPR-067 seguem com o outro agente e o orquestrador.
