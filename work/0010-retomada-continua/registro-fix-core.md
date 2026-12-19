# Registro: repasse do BUILD, achado 1 (mínimo de quatro palavras até W)

Só teste. Produção e `Aligner.kt` da árvore principal intactos.

## O que mudou

- `core/src/test/.../align/AlignerRetomadaTest.kt`: novo `aposFalhaTresPalavrasExatasAteWNaoRetomamEQuartaRetoma`. Nos três perfis de `PerfisDoApp`: após falha, três palavras exatas e únicas terminando no token 20 (além de 5 tokens, dentro de W) mantêm cursor 10, highWater 10 e `Move.Stay`. A quarta palavra leva o cursor a 20 com `Move.Recovery`.
- `core/src/test/.../align/ReproducaoVoskTest.kt:10`: KDoc agora cita `PrompterInicioEFimTest.parametrosDoAppSaoOsDaReproducao` (o teste está nessa classe, não em `PrompterViewModelTest`).

## Prova de utilidade (cópia `scratchpad/fixA`, sem .git, .tools, build, local.properties)

Ambiente: `JAVA_HOME`, `ANDROID_HOME`, `GRADLE_USER_HOME` de `.tools`, `./gradlew.bat --offline`.

1. Com a guarda: `:core:test --tests '*AlignerRetomadaTest'` -> `BUILD SUCCESSFUL`, 14 testes, 0 falhas.
2. Sem a guarda (linha 137 de `Aligner.kt` virou `if (heard.count(::isDistinctive) >= RECOVERY_DISTINCTIVE_WORDS) {`, sem `heard.size >= RECOVERY_WORDS &&`):

```
AlignerRetomadaTest > aposFalhaTresPalavrasExatasAteWNaoRetomamEQuartaRetoma FAILED
    java.lang.AssertionError at AlignerRetomadaTest.kt:151
14 tests completed, 1 failed
BUILD FAILED
```

Só o teste novo falhou (linha 151: o cursor saltou de 10 com três palavras).

3. `Aligner.kt` restaurado na cópia (diff contra a árvore principal: idêntico): `BUILD SUCCESSFUL`.

## Árvore principal

`./gradlew.bat --offline :core:test :core:ktlintCheck` -> `BUILD SUCCESSFUL`. `:core` soma 134 testes, 0 falhas, 0 ignorados (133 + 1 novo).
