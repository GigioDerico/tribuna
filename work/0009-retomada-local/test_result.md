# Resultado de testes — 0009-retomada-local

**Data:** 2026-12-04 · **Resultado:** verificações locais passaram, validação em aparelho bloqueada.

| Critério | Evidência executada | Resultado |
|---|---|---|
| AC1 | Núcleo e ViewModel com FakeSpeechEngine. Hipóteses distantes repetidas conservaram o cursor e a fase de leitura. O lote com prefixo comum no caso do T01 também conservou o cursor. | Passou em JVM |
| AC2 | Núcleo testa palavra exata na mesma frase e rejeição de sequência ambígua ou em outra frase. A revisão reproduziu a falha de ambiguidade ao remover a proteção e restaurou a fonte. | Passou em JVM |
| AC3 | Núcleo testa leitura contínua entre frases e recuo limitado. ViewModel testa um resultado com dez palavras. | Passou em JVM |
| AC4 | FakeSpeechEngine verifica reposicionamento, descarte de evento atrasado e avanço com a sessão nova. | Passou em JVM. Toque na tela e Vosk pendentes em aparelho. |

`assembleDebug :core:test testDebugUnitTest lint ktlintCheck verifyMergedManifest` terminou em `BUILD SUCCESSFUL`. Os relatórios XML somam 126 testes do núcleo e 30 do app, sem falhas, erros ou ignorados. Os manifestos mesclados debug e release declararam somente `RECORD_AUDIO`.

- [Saída do Gradle](evidencias/gates.txt)
- [Resultado do ADB](evidencias/adb-devices.txt)
- APK de teste em `app/build/outputs/apk/debug/app-debug.apk`.
- Cópia local preservada em `.tools/apks/tribuna-0.1.0-debug-retomada-local.apk`, fora do Git.
- SHA-256 da cópia: `d0af5097c7f7f85c8ad858aef95f31d0c6322df821a4e444e6f8666685816471`.
- O APK de teste é a variante `debug`, versão `0.1.0` (código 1), identificador `io.github.gigioderico.tribuna.debug`. Instala em paralelo à versão de produção. Pode atualizar uma instalação debug com a mesma assinatura.

O ADB enumerou zero dispositivos. O SDK local não contém emulador. A leitura com o microfone, a rolagem e o gesto em aparelho seguem pendentes.
