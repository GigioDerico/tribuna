**Resultado: PASSOU** nos critérios verificáveis por comando (AC1 a AC15, AC13 só na parte de texto). **Pendente de aparelho:** todos os itens "Pendências que só o aparelho valida" do spec. Sem aparelho, nada disso foi testado.

# Testes — 0010-retomada-continua

**Responsável:** qa-publicacao · **Data:** 2026-12-19 · **Commit testado:** nenhum (árvore de trabalho sobre `6943ef1`, sem commit)

## Ambiente

| Item | Valor |
|---|---|
| Aparelho(s) | **Nenhum.** `adb devices` (platform-tools do `.tools`) devolveu lista vazia |
| Ambiente acústico | não aplicável |
| Voz(es) | não aplicável. A reprodução usa os 30 arquivos de eventos (voz sintética, limpo/15 dB/8 dB) |
| Distância do microfone | não aplicável |
| Brilho / modo avião | não aplicável |
| Máquina | Windows 11, JDK 21.0.6, Gradle 9.7.1, `--offline` |

## Execução

| Suíte / comando | Resultado | Evidência |
|---|---|---|
| Gates do implementador: `testDebugUnitTest lint ktlintCheck verifyMergedManifest assembleDebug` (árvore principal) | `BUILD SUCCESSFUL in 33s` (conferido, não repetido) | `evidencias/gates.txt` |
| `testDebugUnitTest` completo, **cópia restaurada** (fora da árvore principal) | `BUILD SUCCESSFUL`; XML: `:core` 133, `:app` 50, `build-logic` 27; 0 falhas, 0 erros, 0 ignorados | `evidencias/qa/suite-completa.txt` |
| `connectedDebugAndroidTest` | **Não rodado: sem aparelho** | — |

Cópia: árvore sem `.git`, `.tools`, `build`, `local.properties` e sem `model-pt`. `Aligner.kt` e `PrompterViewModel.kt` da cópia são idênticos (`cmp`) aos da árvore principal; `diff -rq` de `app/src`, `core/src`, `etapa0` só mostrou "Only in" (modelo ausente na cópia). A árvore principal não foi alterada por mim.

Contagem de testes (Q3): 133 + 50 + 27 = 210 testes executados; nenhum `@Ignore`/`@Disabled` em `app/src` e `core/src` (as 3 ocorrências de "disabled" em `EditorScreen.kt` são `disabledContainerColor`).

## Critérios de aceite

Amostras (Q3/Q7): reprodução com **30 arquivos por perfil** (T01 a T10 x limpo/15 dB/8 dB), **180 casos alheios por perfil**, 3 perfis. Regra: 98% de `tokens − 1` para "chegou ao fim"; parada = maior sequência de eventos sem mudança do cursor até o fim do arquivo; deslocamento = cursor final menos cursor após o prefixo de 4 palavras. Saída impressa pelo teste (XML de `ReproducaoVoskTest`, cópia restaurada):

```
0010 leitura Conservador: 29/30, falhas [T04-snr8], parada 123 eventos
0010 leitura Normal: 30/30, falhas [], parada 98 eventos
0010 leitura Ágil: 30/30, falhas [], parada 98 eventos
0010 alheio Conservador: 0/180 acima de 5, maior 4, menor 0
0010 alheio Normal: 14/180 acima de 5, maior 27, menor 0
0010 alheio Ágil: 18/180 acima de 5, maior 27, menor -3
```

| Critério | Como foi executado | Resultado | Evidência |
|---|---|---|---|
| AC1 chega ao fim | `ReproducaoVoskTest.leitura_chegaAoFimSemParadaLonga` na cópia restaurada. 29/30, 30/30, 30/30; única falha `T04-snr8` no Conservador | PASSOU. (O vermelho contra `6943ef1`, 1/30, está no registro-core, A1; não repeti.) | `evidencias/qa/suite-completa.txt`, XML |
| AC2 parada | Mesmo teste: 123 / 98 / 98 eventos, iguais ao teto | PASSOU (no limite, sem folga) | idem |
| AC3 salto indevido | `falaAlheia_temSaltoLimitado`: 0, 14, 18 de 180; maiores 4, 27, 27; menores 0, 0, −3; nenhum chega ao último token | PASSOU (no limite) | idem |
| AC4 piso | Números idênticos ao piso do spec; teste os fixa. Quebras C1/C5/C8 deixam a reprodução vermelha | PASSOU | idem; `evidencias/prova-do-plano/quebras-core.txt` |
| AC5 cruza frase e respeita W | `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem`, `retomadaConsideraCandidatosAteW`. Quebra C1 (W+1) deixa os dois vermelhos | PASSOU | `evidencias/qa/C1.txt`, XML |
| AC6 k palavras perto | `aposFalhaKPalavrasPertoRetomamNaFraseSeguinte` verde | PASSOU | XML `AlignerRetomadaTest` |
| AC7 na dúvida espera | `aposFalhaSequenciaRepetidaAteWMantemOCursor` (C5 deixa vermelho), `aposFalhaPalavrasComunsNaoRetomamAteW`, `aposFalhaUmaPalavraIsoladaNaoMoveOCursor`, `aposFalhaRetomadaNaoRecuaAlemDeHighWaterMenos3` verdes; menor deslocamento da reprodução −3 (nunca abaixo) | PASSOU | `evidencias/qa/C5.txt`, XML |
| AC8 antigos preservados | Os 3 testes do AC8 viraram os de destino da tabela do plano; o quarto (`saltoDentroDaJanelaAntigaT01...`) é justificado no `impl_plan.md`. Total de testes sobe para 133; 0 ignorados | PASSOU (conferi contagem e ausência de `@Ignore`; não reli o diff teste a teste) | `impl_plan.md` §Testes antigos; XML |
| AC9 iniciar depois do fim | `iniciarDepoisDoFim_comecaDoInicio`, `iniciarComOCursorNoUltimoToken_semTerPassadoPorFinished_comecaDoInicio` verdes. Quebra V8 deixa `iniciarDepoisDoFim` vermelho (plano; não repeti) | PASSOU | XML `PrompterInicioEFimTest` |
| AC10 volta à mesma palavra | `leituraInterrompida_voltaAMesmaPalavra_mesmoComAjusteNoMeio`, `leituraInterrompidaDepoisDeFalha_avancaComAProximaFala`, `ajusteDuranteALeitura_naoPerdeOPonto`. Quebra V3 deixa o último vermelho | PASSOU | `evidencias/qa/V3.txt` |
| AC11 Reiniciar no fim | `reiniciarNoFim_abreLeituraNova`, `reiniciarNaPausa_naoZeraOCronometro`, `start_fromFinished_resetsPositionBeforeOpeningTheMicrophone` verdes | PASSOU | XML |
| AC12 falha ao preparar | `falhaAoPreparar_tentarDeNovoComMotorRecuperado_le`, `..._ComNovaFalha_mantemAMensagem`, `..._usarConstante_leSemMicrofone`, `falhaDeCapturaNaoMostraFalhaDePreparo`, `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` verdes. Quebra V6 deixa o último vermelho | PASSOU nos três caminhos de ViewModel. **Tela em si: pendente de aparelho** | `evidencias/qa/V6.txt` |
| AC13 texto | `strings.xml`: `voice_prepare_failed` = "Não foi possível preparar o reconhecimento de voz.", `voice_prepare_retry`, `voice_prepare_use_constant`. Classe do painel presente no dex do APK. Painel só recebe tema e dois callbacks (plano) | PASSOU no texto; visual e 48 dp pendentes de aparelho | `grep` em `app/src/main/res/values/strings.xml` |
| AC14 entrega | `testDebugUnitTest lint ktlintCheck verifyMergedManifest` | PASSOU (gates do implementador, `BUILD SUCCESSFUL`, manifesto só `RECORD_AUDIO`). Não repeti lint/ktlint: cópia sem modelo e o revisor usa a árvore principal | `evidencias/gates.txt` |
| AC15 dois segundos | Seis `fim_*` verdes. V7 (1.999 ms) deixa 4 vermelhos; V9 (cada fala reinicia) deixa `fim_falaQueMantemOUltimoToken_naoReiniciaAContagem`; V10 (não cancela) deixa 4 | PASSOU | `evidencias/qa/V7.txt`, `V9.txt`, `V10.txt` |

## APK entregue (`app/build/outputs/apk/debug/app-debug.apk`)

| Item | Valor |
|---|---|
| Permissões (`aapt dump permissions`) | só `android.permission.RECORD_AUDIO` |
| Identificador / versão | `io.github.gigioderico.tribuna.debug`, versionCode 1, versionName 0.1.0; minSdk 26, targetSdk 36 |
| Tamanho | 86.415.275 bytes |
| SHA-256 | `6e659105ed7c86a8ca0c8119091a38c5c20634712fdf7e2254bde8b8675c5017` |
| Modelo | `final.mdl` 13.549.849 B, `Gr.fst` 16.007.119 B, `HCLr.fst` 15.510.922 B (batem com o plano nos dois primeiros; real, não ponteiro LFS) |
| Eventos de teste | nenhum arquivo `retomada`/`etapa0` no APK |
| Código novo | `VoicePrepareFailedOverlay` no dex; APK (15:49) é posterior às fontes de `app/` e `core/` (nenhum arquivo de código mais novo que ele) |
| Assinatura | debug (CN=Android Debug), SHA-256 do certificado `1c8233b2…584709` |
| Comparação com `.tools/apks/tribuna-0.1.0-debug-retomada-local.apk` | **Mesmo pacote, mas certificado diferente** (`1d3a5859…b2478`). **Não atualiza por cima**: o Android recusa com `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Desinstale o Tribuna debug antes (apaga só os ajustes) |

## Métricas da Etapa 0 (quando aplicável)

Não aplicável a esta tarefa. As métricas da reprodução estão em Critérios (AC1 a AC3).

## Teste falso (Q2)

Cópia fora da árvore principal; quebra aplicada por troca exata de texto, só a classe pertinente rodada, arquivo restaurado depois (cada arquivo conferido com `cmp` e a suíte completa rodou verde ao final). Script: `evidencias/quebras-qa.py`; saídas em `evidencias/qa/`.

| Quebra | Testes que ficaram vermelhos |
|---|---|
| C1: alcance W + 1 | `retomadaConsideraCandidatosAteW`, `aposFalhaQuatroPalavrasRetomamEmOutraFraseAteWENaoAlem` |
| C5: `firstOrNull` no lugar de `singleOrNull` até W | `aposFalhaSequenciaRepetidaAteWMantemOCursor` |
| V3: ajuste zera a posição do alinhador | `ajusteDuranteALeitura_naoPerdeOPonto` |
| V6: sem guarda `startRequest` | `sairEnquantoOMotorPrepara_naoAbreOMicrofoneDepois` |
| V7: atraso de 1.999 ms | `fim_recuoAutomaticoCancela`, `fim_pausaCancela_eRetomarContaDoZero`, `fim_falaQueMantemOUltimoToken_naoReiniciaAContagem`, `fim_soDepoisDeDoisSegundosNoUltimoToken` |
| V9: cada fala reinicia a contagem | `fim_falaQueMantemOUltimoToken_naoReiniciaAContagem` |
| V10: contagem não cancelada | `fim_recuoAutomaticoCancela`, `fim_pausaCancela_eRetomarContaDoZero`, `fim_toqueEmOutraPalavraCancela`, `fim_encerrarESegundoPlanoCancelam` |

Linhas de base (sem quebra) verdes antes de cada grupo (`BASE-core`, `BASE-app`). Todas as 7 quebras acusaram, como o plano previu. Desfeitas: sim.

## Não testado

- **Aparelho:** nenhum conectado. Nenhum teste instrumentado, nenhuma voz humana. Pendentes (spec): leitura do T01 com voz humana nos três perfis; ruído e eco de salão; improvisar 30 s e voltar; zero saltos errados no L30; latência abaixo de 500 ms no Ágil; Fim, "Reiniciar" e "Voltar ao Editor" + Iniciar pela tela; tela de falha do motor (legibilidade, 48 dp, botões). **Ninguém deve afirmar que o problema relatado está resolvido em uso real.**
- O limite "ao menos duas palavras não comuns" é PROVISÓRIO e só foi medido com voz sintética.
- Não repeti lint, ktlint e `verifyMergedManifest` (provados em `gates.txt`); `assembleDebug` do gate gerou o APK conferido acima.
- Quebras C5/C8/V1/V8 etc. do plano que não repeti estão só no registro do arquiteto.
- Preview Compose do painel novo não existe (registro-app, desvio 2).

## Roteiro curto de teste manual (usuário)

1. Desinstale o Tribuna debug antigo (certificado diferente), instale `app-debug.apk`, conceda o microfone.
2. Cole um texto de teste de `etapa0/textos/` (nunca um discurso pessoal), modo Voz, sensibilidade Normal. Leia em voz alta do início ao fim: o texto deve acompanhar e, ao chegar na última palavra, esperar cerca de 2 s e mostrar "Fim".
3. Meio da leitura, fale algo alheio por uns 10 s e volte ao texto repetindo 4 palavras seguidas de um trecho à frente (mesmo em outra frase): deve retomar. Fale uma só palavra ou uma frase repetida no texto: não deve mover.
4. No "Fim", toque "Reiniciar": volta ao topo, cronômetro em zero, e a voz volta a acompanhar.
5. Leia até o fim, "Voltar ao Editor", Iniciar de novo: começa do início.
6. Encerre no meio, mude o tamanho da fonte, Iniciar: continua na mesma palavra.
7. Repita 2 em Conservador e em Ágil. Anote qualquer salto errado (palavra, trecho, perfil), sem copiar o discurso.
8. Se conseguir forçar falha do motor (por exemplo, modelo corrompido na instalação de teste): mensagem em português com "Tentar de novo" e "Usar só o modo Constante", botões fáceis de tocar.
