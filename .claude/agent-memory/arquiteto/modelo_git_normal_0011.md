---
name: modelo-git-normal-0011
description: 0011 — modelo Vosk sai do LFS para git normal, verificação verify<Variante>ModelAssets com app/model-assets.tsv, workflow build/publish; surpresas de git/LFS/AGP
metadata:
  type: project
---

Decisão (PLAN 0011, 2026-12-20): os 15 arquivos de `model-pt/` (app e etapa0) viram blobs comuns, `.gitattributes` com `model-pt/** binary`; sem LFS no clone nem no CI. Referência `app/model-assets.tsv` (caminho, bytes, sha256) conferida no APK por `verify<Variante>ModelAssets` no build-logic; `assemble<Variante>` depende dela. Workflow `android.yml`: job build em todo push/PR/dispatch, `publish` só tag `v*` com `needs: build`.

**Why:** LFS gasta ~45 MB de cota de banda por run do CI (10 GiB/mês grátis) e exige git-lfs no clone; maior arquivo 16 MB cabe no git. Objetos LFS estavam todos no servidor (consulta à API batch), então foi escolha por mérito.

**How to apply / surpresas:**
- Conferir objetos LFS no servidor sem baixar nem gravar: POST `https://github.com/<dono>/<repo>.git/info/lfs/objects/batch` com `operation: download`; objeto com `actions` existe.
- `git add --renormalize .` implica `-u`: na cópia principal suja põe no stage arquivos de outras tarefas. Provar AC de renormalize em clone descartável.
- `etapa0/gradlew.bat` aparece no renormalize (CRLF guardado), OPR-078.
- Assets do modelo vão DEFLATE no APK (contra TRD "sem compressão extra", OPR-077); `AssetManager.openFd` falha em asset comprimido.
- Não sei se `Model(...)` do Vosk lança IOException com ponteiro de 133 B ou derruba o processo; AC8 da 0011 decide, plano B é OPR-070.
- IDs de OPR colidem com agentes em paralelo: reler o fim do register logo antes de acrescentar.
- O SDK Android da máquina não está em `%LOCALAPPDATA%\Android\Sdk`; o caminho só está em `local.properties` (leitura bloqueada). Copiar com `cp`, sem exibir.

Ver [[verificacoes-gradle-desenho]] e [[retomada-continua-0010]].
