# Handoff — continuar o launcher em outra sessão

Lê este arquivo primeiro. Ele resume onde o projeto parou e o que a próxima
sessão precisa para continuar sem reler tudo.

## 1. Onde estamos

- Branch: `feature/rotinas` (sem upstream, sem push — tudo local).
- Base: `main`. NÃO dar merge ainda: estamos na Fase 2 da build.
- Últimos commits (todos locais, `git log --oneline` confirma):
  - Fase 1: `64bb97e feat: add weekly routines with enforced blocks`,
    `c358fb5 fix(rotinas): refresh status after background reconciliation`.
  - Fase 2: 11 commits de `320a1ca` (modelo de pausa) até `20dc283`
    (docs da verificação). Ver a lista completa no git log.
- Resumo da feature (o que entrega + evidências de aparelho):
  `RESUMO-ROTINAS.md` — é o documento vivo, atualizado ao fim de cada fase.
- Specs e planos (gitignored, ficam no working tree em
  `docs/superpowers/` — NÃO viajam no git; se a próxima sessão for um clone
  novo, pedir estes arquivos ao usuário):
  - `docs/superpowers/specs/2026-10-27-rotinas-design.md` (design geral)
  - `docs/superpowers/specs/2026-10-29-pausa-planejada-design.md` (delta Fase 2)
  - `docs/superpowers/plans/2026-10-29-pausa-planejada.md` (plano executado)
  - Ledger da Fase 1: `.superpowers/sdd/2026-10-27-rotinas-fase1/progress.md`
    (o ledger da Fase 2 foi apagado ao fechar o plano, conforme o processo;
    o histórico está nos commits + `RESUMO-ROTINAS.md`).

## 2. O que está pronto

**Fase 1 — rotinas semanais com enforcement.** Agenda em texto; bloco =
comportamento reutilizável (`dnd:`, `libera:`, `esconde:`); rotina (`normal`)
aponta blocos a dias (`seg`…`dom`) e horários; `24:00`, overnight com split na
meia-noite. Enforcement: Shizuku `pm suspend`/`unsuspend` com registro em
`files/suspensos.txt`, guard de acessibilidade (volta pra home), DND oficial
com reafirmação/restauração (`files/modo_aplicado.txt`, boot id via
`BOOT_COUNT`), alarme exato por fronteira (+ fallback inexato). Rascunho à
meia-noite, cota de blocos 3/9, skip (`pular hoje`) e desligar
(`desligar rotinas`) com 60 s + frase (colar bloqueado). Home mostra linha do
bloco + avisos por prioridade. 228 testes JVM no aceite.

**Fase 2 — pausa planejada.** `rotina pausa` vira a rotina efetiva no período
(precedência: desligadas > pausa > normal; skip por cima). Regras: mín 2 dias,
início amanhã+, teto 45 dias, uma por vez, cooldown +3 dias; antes de começar
edita/cancela (só confirmação); ativa só estende (≤3× de 1–7 dias) e aceita
≤2 edições na rotina. Pausa precisa diferir da normal (comparação semântica;
vazia vale). Criar não pede nada; estender pede 60 s sem frase. Travas: seção
pausa e blocos dela bloqueados com pausa ativa; rascunho que igualaria não
promove; pausa terminada se limpa sozinha (banca `anteriorFim`); cancelar
futura NÃO banca cooldown. Chaves `rotinas_pausa_*` (início/fim ISO,
extensões, edições, anterior_fim). 253 testes JVM, 0 falhas.

## 3. O que falta (ordem sugerida)

1. **Fase 3** — alteração de rotina com 60 s + frase + cota 2/6, ajustes
   temporários, troca de dia (ver design §2.4/§5).
2. **Fase 4** — grade semanal (o editor de texto vira modo avançado).
3. **README.md e `docs/notas-tecnicas.md`** — a feature não aparece neles.
4. **Menor deferido**: linha da home mostra só o início (`Pause starts 05/11`);
   o plano pedia o intervalo.
5. **Correção cosmética restante**: aviso de DND da home pode atrasar um tique.

## 4. Convenções (não negociar sem motivo)

- Commits em inglês, imperativo, minúsculo, sem ponto:
  `feat(rotinas): ...`, `fix(rotinas): ...`, `docs: ...`, `test: ...`.
  Nunca `--no-verify`; hook commitlint reclama de trailer de issue ausente,
  mas segue sem issue quando não há (aviso esperado).
- Código/comentários/Javadoc em inglês; português só em anotação pessoal.
  Strings de UI em inglês; dia (`seg`…`dom`) e frases de atrito em português.
- TDD de verdade: teste primeiro, ver falhar, mínimo para passar, ver passar.
  Android glue (Modo/Activity) não tem teste JVM — verifica no aparelho.
- Gate antes de fechar qualquer tarefa:
  `gradle :app:testDebugUnitTest` (esperado: 253 testes, 0 falhas),
  `gradle :app:assembleDebug`, `git diff --check`.
- `docs/superpowers/` e `.superpowers/` são gitignored. `notas.md` na raiz é
  pré-existente e untracked — não mexer, não commitar.
- Processo que funcionou: brainstorming → design curto → plano em
  `docs/superpowers/plans/` → executar nativo com ledger → revisão fresca no
  fim com um modelo forte → um passe de correção → docs.

## 5. Aparelho de teste

- Samsung SM-M526B, Android 13. App descartável: **Brawl Stars**
  (`com.supercell.brawlstars/.GameApp`) — nunca mexer em saves do usuário.
- ADB Wi-Fi: o serial muda a cada pareamento
  (ex.: `adb-RXCT7023JAX-sfiUTD (2)._adb-tls-connect._tcp`); resolver com
  `adb devices` e exportar `ANDROID_SERIAL='<serial>'` em vez de `-s`.
  Parear com `adb pair IP:PORTA` (pede o código) quando sumir da lista.
- Shizuku 13.6.0: iniciar com o `libshizuku.so` do `pm path
  moe.shizuku.privileged.api`; `pidof shizuku_server` confirma. Parar com
  `kill -9` no pid após os testes. Shizuku parado = enforcement parcial
  (só esconde).
- Alarmes exatos concedidos (`SCHEDULE_EXACT_ALARM: allow`); conferir com
  `dumpsys alarm | grep -A1 FRONTEIRA` (`window=0 exactAllowReason=permission`).

## 6. Disciplina de aparelho (aprendida à força)

- NUNCA apagar `files/suspensos.txt` nem `files/modo_aplicado.txt` com o efeito
  aplicado: o reconciliador só solta o que tem registro. Se orfanar um app
  suspenso: `adb shell pm unsuspend --user 0 <pacote>`. Se orfanar o DND:
  `adb shell cmd notification set_dnd all`.
- Restaurar baseline **pelos caminhos do app** (desligar rotinas, deixar a
  fronteira liberar) antes de reescrever prefs; reescrever prefs por cima de
  estado aplicado orfana o estado.
- Baseline de prefs: `/tmp/opencode/prefs-baseline-now.xml` (**/tmp apaga no
  reboot do host** — recapturar no início da sessão com
  `run-as com.minimal.launcher cat shared_prefs/minimal_launcher.xml`).
- Comparar com `cmp -s` após restaurar; conferir DND (`mInterruptionFilter=1`),
  Brawl `suspended=false`, `ls files` sem registros, home limpa.
- Editor de texto via adb: `input keyevent 112` (forward-delete) apaga pra
  frente; navegar com DPAD + `keyevent 123` é impreciso — preferir reescrever o
  campo inteiro. DatePicker: tocar dia → OK → OK → confirmar.
- Fuso: `cmd alarm set-timezone <Olson>` + `settings put global
  auto_time_zone 0`; sempre restaurar `America/Sao_Paulo` + `auto_time_zone 1`.

## 7. Para retomar

1. `git status` (esperado: limpo, só `?? notas.md`), `git log --oneline -5`.
2. Recapturar baseline de prefs; `adb devices` + Shizuku.
3. Ler `RESUMO-ROTINAS.md` §2A/§3 (evidências) e §6 (pendências).
4. Próxima tarefa: Fase 3 pelo design §2.4/§5 — começar com brainstorming.
