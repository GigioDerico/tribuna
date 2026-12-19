# Registro Parte A (motor-voz)

- Feito: A1 (30 eventos copiados para `etapa0/eventos/retomada-0010/`, `testes-core.patch` aplicado) e A3 (`Aligner.recover` com duas buscas; `sentenceStarts` removido; `RECOVERY_DISTINCTIVE_WORDS = 2` em `AlignConstants`, KDoc "PROVISÓRIO (0010)"). Sem commit, sem `git add`.
- Arquivos: `core/build.gradle.kts` (via patch), `Aligner.kt`, `AlignConstants.kt`, 4 testes em `core/src/test/.../align/`, `ReproducaoVoskTest.kt` (novo), `etapa0/eventos/retomada-0010/*.txt`.
- Desvios: nenhum. Só diferença de forma: usei import de `RECOVERY_DISTINCTIVE_WORDS` e `RECOVERY_WORDS`, e atualizei o KDoc de `recover`.
- Vermelho (A1, `./gradlew.bat --offline :core:test --continue`): `133 tests completed, 10 failed`; `0010 leitura Conservador: 1/30 ... parada 559 eventos`. Falhas: 5 em AlignerRetomadaTest, puloDentroDeWT01, falaAlheia_temSaltoLimitado, leitura_chegaAoFimSemParadaLonga (e os 2 de Boundary), como o plano.
- Verde (A3, `./gradlew.bat --offline :core:test :core:ktlintCheck`): `BUILD SUCCESSFUL in 53s`; XMLs somam 133 testes, 0 falhas. Saída:
    0010 alheio Ágil: 18/180 acima de 5, maior 27, menor -3
    0010 alheio Normal: 14/180 acima de 5, maior 27, menor 0
    0010 leitura Ágil: 30/30, falhas [], parada 98 eventos
    0010 leitura Conservador: 29/30, falhas [T04-snr8], parada 123 eventos
    0010 leitura Normal: 30/30, falhas [], parada 98 eventos
    0010 alheio Conservador: 0/180 acima de 5, maior 4, menor 0
