---
name: q2-guardas-redundantes-e-arvore-suja
description: 0012 — guarda verde sozinha pode ser redundância (quebre em par antes de classificar); com diff não commitado, restaure por conteúdo, nunca com git checkout; confira o patch de testes do arquiteto quando o construtor pular o vermelho
metadata:
  type: feedback
---

Na 0012 (2026-12-19), o `retryVoiceInPause` tinha duas defesas para o mesmo caso: um contador (`micRetryRequest++` em `endReading`/`changeMode`) e a conferência de fase e modo no fim da corrotina. Cada quebra sozinha ficou verde (R11–R14), e o "só contador" também (R15b). Os pares (sem contador **e** sem fase; sem contador **e** sem modo) ficaram vermelhos. Então era redundância, não teste faltando, e o achado ficou MENOR. Guardas que nenhum caminho do app alcança (fase de `closeOrphanCapture`, motor em `Idle` no retry) também ficaram verdes; viraram MENOR no OPR-076, porque nenhum AC da tarefa cobria o caso.

**Why:** classificar cada verde como "guarda sem teste" infla os achados e pode reprovar algo protegido em dobro. O contrário também vale: só o par mostra se existe teste para o comportamento.

**How to apply:**
- Quando duas condições protegem o mesmo resultado, quebre cada uma sozinha **e** as duas juntas. Só o par verde é lacuna de teste.
- Antes de rebaixar um verde para MENOR, confira com grep que nenhum chamador da UI chega ao estado.
- A tarefa revisada vem sem commit. Restaure o arquivo regravando o conteúdo salvo antes da quebra, num `finally`. Faça backup e `sha1sum` dos arquivos antes e rode `sha1sum -c` no fim. Um `git checkout --` apagaria o trabalho do construtor. Isso corrige [[q2-script-gradle-etapa0]] para árvore suja.
- Arquivos do app com CRLF: o script tem de converter `\n` para `\r\n` no texto procurado. Confira o recuo real com `cat -A` quando aparecer "TEXTO APARECE 0x".
- Se o construtor pulou o vermelho de comportamento, rode `git apply -R --check <patch de testes do plano>`. Se passar, os testes são os que o arquiteto provou, e o vermelho dele vale.
- Inclua no lote as quebras **literais** do AC19 (inverter a ordem, `if (true)` na guarda), não só variantes. O advisor apontou que eu tinha só variantes de duas delas.
- Depois do lote, rode os gates de novo com `--rerun-tasks`: lint e ktlint em cache não provam nada depois de 30 regravações.

Ver [[q2-variantes-guardas-alinhador]] e [[q2-cobrir-todos-eventos-sessao]].
