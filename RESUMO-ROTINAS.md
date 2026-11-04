# Rotinas — resumo das Fases 1, 2 e 3

Branch: `feature/rotinas`. Fases 1, 2 e 3 em commits locais; sem push.
Resumo atualizado em 30/10/2026.

Aparelho dos testes destrutivos: **Samsung SM-M526B**, Android 13 (SDK 33), ADB Wi-Fi
(`adb-RXCT7023JAX-sfiUTD`).
Shizuku: **13.6.0.r1086.2650830c**.
Alarme exato: **concedido** (`SCHEDULE_EXACT_ALARM: allow`,
`exactAllowReason=permission`, `window=0`).
App descartável: **Brawl Stars** (`com.supercell.brawlstars`, `.GameApp`).

---

## 1. O que a feature é

A agenda é escrita em **texto**. Um **bloco** descreve um comportamento e não tem
horário; uma **rotina** aponta para o bloco nos dias e horários escolhidos:

```
bloco estudo
  dnd: alarmes
  libera: telefone, notas
  esconde: instagram, tiktok

rotina normal
  seg-sex 08:00-12:00 estudo
  sab-dom 09:00-11:00 estudo
```

- Blocos são globais e reutilizáveis: o mesmo bloco pode aparecer em várias
  rotinas e dias. Bloco sem comportamento não é aceito.
- Dias: `seg`, `ter`, `qua`, `qui`, `sex`, `sab`, `dom`; listas (`seg,qua`) e
  faixas (`seg-sex`). Sem dia, a rotina vale todos os dias.
- `HH:MM-HH:MM`; `24:00` é meia-noite; fim menor que o início atravessa a
  meia-noite e o lado de cada dia pertence ao bloco. Na visão do dia, a entrada
  é partida na meia-noite (`from yesterday` / `until tomorrow`).
- `dnd:` aceita `nada`, `alarmes`, `prioridade` e `nao mexer`.
- `esconde:` e `libera:` são comportamentos do bloco, não uma lista fixa de apps.

### Atrito e limites da Fase 1

- Editar um bloco usado **não muda o bloco em vigor na hora**: vale a partir da
  próxima meia-noite, como rascunho. A cota é **3 blocos por semana** e
  **9 por mês**; reeditar o mesmo bloco no mesmo dia conta uma vez só. A cota de
  **alteração de rotina (2/6)** só entra na Fase 3; na Fase 1 o editor de texto
  grava direto.
- **Skip** (`pular hoje`): pula somente a ocorrência ativa, inclusive a metade
  depois da meia-noite de uma entrada que atravessa o dia. O próximo bloco do
  mesmo dia continua valendo. A chave guarda a data de início da ocorrência.
- **Desligar rotinas** (`desligar rotinas`): para tudo e devolve o telefone;
  texto e blocos continuam guardados. Religar reaplica o que estiver ativo.
- Os dois usam **60 s de espera + frase digitada**. Colar, selecionar e sugestões
  estão bloqueados no campo; o botão só habilita com a frase exata.
- Alterar a **rotina** (não o bloco) com frase e cota 2/6 é Fase 3; na Fase 1
  o editor de rotina grava direto.

### Pausa planejada (Fase 2)

- Uma **pausa** é um período futuro em que a `rotina pausa` substitui a
  `rotina normal`; no fim, a normal volta sozinha. Precedência: desligadas >
  pausa > normal; o skip age por cima de tudo.
- Regras: mín 2 dias, começa amanhã ou depois, teto de 45 dias no total, uma
  por vez, próxima só 3+ dias após o fim anterior. Antes de começar edita ou
  cancela (só confirmação); depois de começar trava — só estende (até 3× de
  1–7 dias) e aceita no máx 2 edições na rotina.
- A rotina de pausa é obrigatória e semanticamente diferente da normal (vazia
  vale; iguais é rejeitado). Criar a pausa não pede nada (criar já é o atrito);
  estender pede 60 s de espera, sem frase.

---

## 2. O que a Fase 1 entrega

### Motor (puro, sem Android — JUnit)

- `Dias`, `RotinaParser`, `RotinaWriter` — dias, blocos, rotinas, comentários e
  reescrita preservando o resto do texto.
- `Rotina`, `Agenda`, `Perfil`, `Estado`, `NivelDnd`, `OcorrenciaDoDia` — modelo
  e resposta para um instante. Blocos sobrepostos se somam: o mais restritivo
  vence.
- `RotinaEngine` — ocorrência ativa, próxima fronteira e estado do dia.
- `Rascunho`, `CotaBlocos` — vigência na meia-noite e cota 3/9.
- `DndPlano` — decisão pura de aplicar, reafirmar, restaurar ou limpar, incluindo
  a diferença entre "o telefone esqueceu no reboot" e "alguém mudou na mão".

### Persistência e importação

- Chaves novas no `Prefs`: `rotinas_ativa`, `rotinas_rascunho`,
  `rotinas_rascunho_em`, `rotinas_rascunho_falhou`, `rotinas_ligadas`,
  `rotinas_cota_blocos`, `rotinas_skip` e `rotinas_aviso_dnd`; `rotinas` é a
  chave antiga, lida só enquanto a migração não grava a nova.
- Exportar/importar configurações cobre todas elas. Importação inválida é
  rejeitada e mantém o texto anterior; importação válida vira o texto ativo e
  limpa rascunho, skip e aviso.
- O estado do que foi aplicado ao telefone fica em arquivo próprio,
  `files/modo_aplicado.txt` (DND aplicado/antes/boot) e `files/suspensos.txt`
  (pacotes suspensos com horário). Esses arquivos **não entram no backup** de
  propósito: eles descrevem o que este telefone tem agora; importar o estado de
  outro aparelho restauraria um DND ou uma suspensão que não existem aqui, e o
  caminho de volta ficaria errado. O backup leva a intenção (texto, rascunho,
  skip), não o efeito aplicado.

### Enforcement

- **DND** pela API oficial: aplica o filtro do bloco, grava o valor anterior
  **antes** da chamada ao sistema e restaura no fim. Mudança manual durante o
  bloco é reafirmada no tique seguinte e a home avisa; mudança manual no último
  minuto vence e não é sobrescrita. O registro usa a **contagem de boot** do
  sistema (`Settings.Global.BOOT_COUNT`), não relógio menos uptime.
- **Suspensão de apps** via Shizuku (`pm suspend` / `pm unsuspend`), com registro
  gravado antes da chamada e reconciliação no início, nas fronteiras e ao voltar
  para a home. Sem Shizuku, o **guard de acessibilidade** devolve para a home
  quando um app escondido é aberto.
- App suspenso não abre pelo launcher, por outro launcher ou por `am start` — o
  próprio sistema mostra `SuspendedAppActivity` (o caminho por notificação não
  pôde ser sintetizado no teste, mas passa pela mesma suspensão do sistema). Com
  o fallback de acessibilidade, o app pode abrir por um instante e é devolvido
  para a home; ele não é morto.
- **Fronteiras com a tela apagada**: `SCHEDULE_EXACT_ALARM` + alarme exato;
  sem a permissão, o alarme vira inexato e a tela de rotinas avisa. Testado em
  `Dozing`/`DOZE_SUSPEND`.
- **Reboot**: o launcher é o app home e reconcilia no arranque; o app suspenso
  continua suspenso com o registro até o Shizuku voltar. A limitação fica visível
  (`Blocks are only hiding apps`).

### Telas e textos

- **Home**: linha do bloco (`perfil · until HH:MM`, `+N`, `· skipped today`,
  `Routines off`) e linha de aviso com prioridade (falha de rascunho > DND
  reposto > suspensos pendentes > enforcement parcial > DND sem acesso). Tocar
  na linha sem bloco abre as rotinas; com bloco, abre o atrito de saída.
- **Rotinas**: quadro de status (DND, alarme exato, Shizuku, guard, enforcement,
  pendências), visão de hoje com as entradas partidas na meia-noite, lista de
  blocos com uso e cota, rascunho pendente, editor de texto e switch de ligar/
  desligar com o atrito.
- **Editor de bloco**: DND, `libera`/`esconde` por toque, apps protegidos
  (launcher, telefone, Configurações, relógio, Shizuku, teclado, System UI e
  instalador) sempre liberados, cota e confirmação "amanhã à meia-noite" ou
  "agora" conforme as rotinas estejam ligadas/desligadas.
- Strings de UI e erros em **inglês**; tokens de dia em português; frases de
  atrito `pular hoje` e `desligar rotinas`.
- O editor de bloco ainda se chama `RotinasAppsActivity` por compatibilidade;
  renomear mexe em manifesto, intent e chamadas, então fica para a Fase 4/5.

### Fora de escopo (Fase 4)

- Fase 4: grade semanal com arrasto de blocos.

## 2A. O que a Fase 2 entrega

## 2B. O que a Fase 3 entrega

### Modelo (puro, sem Android — JUnit)

- `CotaRotinas` — 2 por semana, 6 por mês, contando uma vez por dia de criação.
  Pool único: permanente, ajuste, troca e edição da rotina de pausa consomem
  juntos; segundo save no mesmo dia sai de graça.
- `Ajustes` — ajuste (snapshot congelado da data, com a cauda de ontem) e troca
  (duas datas, resolução viva). Parse/serializa com escape (`;` separa, `|`
  separa campo, `\` escapa); malformada cai fora, resto fica.
- Validação pura: hoje..+30 dias, datas distintas, sem sobreposição na mesma
  data, sem troca encadeada, fora de pausa ativa/futura. Dia vazio é recusado
  (para isso existe o pular dia); linha de madrugada (`23:00-07:00`) é recusada
  (o ajuste expira no fim da data).
- `parseDia` — o editor do dia (`HH:MM-HH:MM bloco` por linha): congela as
  regras do bloco vivo, ignora linha em branco, recusa hora ruim, madrugada e
  bloco desconhecido.
- `temEntre`, `semExpirados`, `semInvalidos`, `semData` — cobertura com cauda
  (ajuste vale na data e na madrugada seguinte; swap nas duas datas e nas duas
  madrugadas), expiração (ontem fica, anteontem sai) e limpeza do que a pausa
  engoliu ou do que passou.
- `Modo.checarRotina` — a decisão pura da permanente: desligadas liberam tudo
  (modo montagem, sem frase/cota/travas); iguais com pausa recusa; orçamento
  da pausa (2 edições ativas) vence a cota quando os dois esgotam; futuro de
  pausa consome só cota, ativa consome cota + orçamento; normal com pausa ativa
  continua editável sem orçamento.
- `RotinaEngine` — rotina efetiva por data (desligadas > pausa > ajuste/troca
  > normal; skip por cima). Troca reancora dias na data vista (a cauda viaja
  para o dia seguinte); ajuste usa o snapshot congelado (reescrita da normal
  não muda nada); pausa vence ajuste na mesma data; fronteiras incluem as
  meias-noites de início/fim de ajuste e troca.

### Persistência e importação

- Chaves novas: `rotinas_cota_rotinas` (linhas `data|millis`) e
  `rotinas_ajustes` (linhas `A|data|…` e `T|data|data`).
- Importação normaliza a cota, descarta linha malformada, expira o vencido e
  descarta o coberto pela pausa importada; texto inválido continua rejeitando
  o arquivo inteiro.

### Enforcement e travas

- Permanente: 60 s + frase `mudar rotina`, valida antes do atrito (rejeição
  não consome nada), grava no rascunho da meia-noite e consome 1 da cota.
  Com desligadas vai direto ao ativo.
- Ajuste/troca: mesma frase, mesma cota, mas aplicam na hora (nunca passam
  pelo rascunho). Remover é confirmação simples, sem cota.
- Criar ou estender pausa sobre data com ajuste/troca é recusado; ajuste em
  data de pausa é recusado; pausa terminada e ajustes expirados se limpam na
  reconciliação; religar revalida (descarta expirado e coberto, com aviso).
- Alarme acorda nas fronteiras de ajuste/troca; home mostra `· adjusted` /
  `· swapped` (pausa tem precedência no texto; pulo não marca).

### Telas

- Dia com navegação (anterior/próximo/DatePicker, até 30 dias à frente),
  "Ajustar este dia" (editor pré-preenchido, data fixa, cauda congelada
  visível) e "Trocar dia" (segundo DatePicker), lista de mudanças com remoção,
  linha de cota 2/6 e 3/9 lado a lado.
- Editor de texto virou editor de rotina (todo save = alteração de rotina);
  a ponte "a frase chega depois" saiu — a frase chegou.

---

### Modelo (puro, sem Android — JUnit)

- `Pausa` — início/fim (`LocalDate`), extensões e edições; lê ISO `yyyy-MM-dd`.
- `PausaRegras` — 2 dias mín, início ≥ amanhã, total ≤ 45, uma por vez,
  cooldown +3 dias, extensão 1–7 dias até 3×, edição ativa até 2×.
- `DiferencaRotinas` — normal×pausa como conjuntos de
  `dias|horários|regras-efetivas` (via `Perfil.assinatura`); ordem, comentários
  e nomes de bloco não contam.
- `RotinaEngine` — rotina efetiva por data (pausa ativa → `agenda.pausa()`) e
  fronteiras incluindo o início/fim da pausa; o skip continua por cima.

### Persistência e importação

- Chaves novas: `rotinas_pausa_inicio`, `rotinas_pausa_fim` (ISO),
  `rotinas_pausa_extensoes`, `rotinas_pausa_edicoes`,
  `rotinas_pausa_anterior_fim` (para o cooldown).
- Importação valida a pausa: datas malformadas derrubam as chaves; total > 45
  ou rotinas iguais rejeitam o arquivo inteiro.

### Enforcement e travas

- `Status.pausaLinha` (`until 31/10` ativa, `starts 05/11` futura).
- Salvar texto que iguala as rotinas com pausa é recusado; com pausa ativa,
  mexer na seção de pausa ou nos blocos dela consome 1 de 2 edições (a 3ª é
  recusada); o editor de bloco recusa bloco usado pela pausa ativa.
- Rascunho vencido que igualaria as rotinas não promove (marca falha e avisa).
- Pausa terminada se limpa sozinha no próximo passe (guardando o fim anterior).

### Telas

- Seção de pausa nas rotinas: estado, planejar (dois DatePickers + confirmação
  simples), estender (1–7 dias + espera de 60 s sem frase), cancelar futuro.
  A visão do dia usa a rotina efetiva; a home mostra `Pause ...` sem bloco
  ativo e abre as rotinas no toque.

---

## 3. Verificação

### Gate

- `gradle :app:testDebugUnitTest` — **327 testes, 0 falhas, 0 erros** (Fase 3:
  +74 testes — cota 13, ajustes 25, checar rotina/ajuste 16, marca 5, motor 8,
  backup 7; 253 da Fase 2 intactos).
- `gradle :app:assembleDebug` — build OK; APK debug instala e abre como home.

### Testes de aparelho

Todos em **28/10/2026**; o teste da madrugada foi feito com o fuso em
`Europe/Paris` e já em **29/10/2026**, depois restaurado para
`America/Sao_Paulo`.

| Teste | Comando | Esperado | Observado |
|-------|---------|----------|-----------|
| Suíte JVM | `gradle :app:testDebugUnitTest` | tudo passa | 229 testes no aceite; 228 depois da limpeza, 0 falhas |
| Build, instalação e home | `gradle :app:assembleDebug`; `adb install -r`; Home | instala e abre como home | OK; launcher é o home padrão |
| Parser e formato novo | digitar `12:30-18:00 estudo` sem `rotina normal`; depois o formato `bloco`/`rotina normal` | erro no primeiro, Save desabilitado; válido habilita | `line 1: schedule line outside a routine; add 'rotina normal' above`; formato novo salvou |
| Visão do dia com meia-noite | bloco `noturno` `23:00-07:00` | partir em `00:00` com `from yesterday`/`until tomorrow` | `00:00–07:00 noturno · from yesterday`, `23:00–24:00 noturno · until tomorrow` |
| Editor de bloco e rascunho | editar bloco usado com rotinas ligadas | grava rascunho para amanhã 00:00; ativo e cota intactos | `The block will apply tomorrow at 00:00.`; só `rotinas_rascunho` mudou |
| Rascunho na meia-noite | esperar o vencimento de um rascunho válido; depois salvar um inválido | válido vira ativo e notifica; inválido mantém o ativo e marca falha | válido: notificação `The schedule from 28/10/2026 is now active.`; inválido: notificação de falha e texto ativo preservado |
| Cota 3/9 | editar 3 blocos usados, tentar o 4º, reeditar um dos 3 | 1/3 → 3/3; 4º recusado; reedição permitida | recusa `Block edit limit reached. Next reset: 2026-11-02.`; reedição manteve 3/3 |
| Importação | exportar; importar texto inválido; importar válido com rascunho/skip | inválido rejeitado e ativo mantido; válido vira ativo e limpa rascunho/skip | `Invalid file` manteve o texto; `Settings restored` aplicou e limpou |
| Alarme exato e fallback | `dumpsys alarm`; `cmd appops set com.minimal.launcher SCHEDULE_EXACT_ALARM ignore` | `window=0`; sem permissão, janela maior e aviso na tela | `FRONTEIRA` às 18:35 com `window=0 exactAllowReason=permission`; negado virou `window=+6m26s91ms` com aviso |
| Suspensão real | bloco escondendo Brawl Stars | `suspended=true` e registro | `suspended=true`; `com.supercell.brawlstars|1793223456585` |
| Caminhos de abertura | `am start`, busca do launcher, One UI, `monkey` | bloqueados ou escondidos | `SuspendedAppActivity` em `am start` e `monkey`; busca sem resultado; One UI caiu nas Configurações. Notificação não sintetizável (`need uid=1000`) |
| Tela apagada | manter a tela apagada na fronteira | aplica e libera em Doze | 18:57/19:00 com `Dozing`/`DOZE_SUSPEND`; suspendeu, alarme exato disparou, liberou |
| Reboot com bloco ativo | `adb reboot` com Brawl suspenso | reconcilia, mantém linha e alarme | boot 223→224; Brawl seguiu `suspended=true` com registro; `20:35` reagendado; Shizuku parado; aviso parcial |
| Limitação de enforcement | parar Shizuku e desligar acessibilidade | app abre; aviso parcial visível | `Blocks are only hiding apps`; Brawl abriu |
| Guard de acessibilidade | ligar o guard e abrir Brawl | volta para a home | log `accessibility returned com.supercell.brawlstars`; `HomeActivity` na frente |
| DND: reafirmação | mudar o DND na mão durante o bloco | próximo tique reafirma e avisa | filtro 1→4; registro `4/1/223`; aviso `Do Not Disturb was changed and put back` |
| DND: morte do processo | `force-stop`, mudar na mão, reabrir | reconcilia ao voltar | filtro 4→1 (manual)→4; registro preservado |
| DND: fim do bloco | deixar o bloco terminar | restaura o valor anterior | filtro 4→1; registro e aviso limpos |
| DND: último minuto | mudar na mão no último minuto | escolha manual vence | filtro ficou em 3; registro limpo; sem sobrescrita |
| Skip | tocar na linha, esperar 60 s, frase errada, colar, frase certa | botão só com a frase; pula só a ocorrência | contagem 60→0; `pular` manteve `SKIP NOW` desabilitado; colar não entrou; `pular hoje` pulou; chave `2026-10-28||19:40-19:44|skip agora` |
| Próximo bloco após skip | esperar o bloco seguinte | próximo bloco vale normalmente | `skip depois` aplicou às 19:46 com DND 4 e Brawl suspenso |
| Desligar e religar | switch das rotinas | desliga restaurando tudo; religa reaplicando; texto guardado | DND 1, Brawl liberado, registros limpos, texto preservado; ao religar voltou DND 4 + suspensão |
| Skip na madrugada | bloco `23:50-00:20`, pular depois da meia-noite | continua pulado no lado do dia seguinte | 00:15 ainda pulado, filtro 1, Brawl livre, chave `2026-10-28||23:50-00:20|noite` |
| Pausa: rotina efetiva | pausa cobrindo hoje via prefs | home mostra a pausa | `pausado · until 23:59`, Brawl suspenso, DND 4 |
| Pausa: travas | salvar texto que iguala; editar bloco da pausa | recusas | `Pause routine must differ from the normal one`; `Block is used by the active pause` |
| Pausa: orçamento | 2 edições com pausa ativa + 3ª tentativa | 2 passam, 3ª recusa | edições 0→1→2; `Pause routine can be edited twice at most` |
| Pausa: planejar/cancelar | UI: pausa de 2 dias a partir de amanhã; depois cancelar | salva, mostra, limpa sem cooldown | `Pause 05/11/2026–06/11/2026`; cancelar zerou tudo (só pausa terminada banca `anteriorFim`) |
| Pausa: cooldown | planejar começando < 3 dias após o fim anterior | recusa | `Next pause starts 3 days after the previous one` |
| Pausa: estender | Extend +1 dia, espera de 60 s sem frase | fim +1, contador 1, tela atualiza sozinha | `Pausing until 01/11/2026 · extended 1/3 · edits 0/2` |
| Pausa: fim | fronteira 00:00 com pausa ativa | libera, restaura DND, limpa, reagenda | filtro 4→1, Brawl livre, `anteriorFim` bancado, próxima 06:00 exata |
| Pausa: alarme | `dumpsys alarm` com pausa futura | FRONTEIRA na meia-noite de início | `origWhen=2026-10-30 00:00:00.000 window=0 exact` |
| Pausa: rascunho que iguala | rascunho vencido que iguala as rotinas | não promove, marca falha, mantém ativo | log `iguala as rotinas com pausa: não promovido` |
| Pausa: home | pausa futura sem bloco ativo | linha de pausa; toque abre rotinas | `Pause starts 05/11` → `RotinasActivity` |
| Pausa: importação (JVM) | `PrefsBackupTest`: válida, igual, > 45 dias, datas ruins | mantém / rejeita / rejeita / limpa chaves | 4 testes verdes |
| Rotina: atrito e cota | editar texto com rotinas ligadas; segundo save no dia | `Change the routine?` 60 s + `mudar rotina`; rascunho à meia-noite, cota 1/2, segundo save de graça | diálogo fotografado; `rotinas_rascunho` + `rotinas_cota_rotinas` no dump |
| Ajuste: criar e remover | dia 31/10 → Adjust → `08:00-12:00 estudo` → 60 s + frase; depois remover | snapshot `A\|2026-10-31\|sab\|08:00-12:00\|…`, home `· adjusted`, cota 1/2; remoção sem atrito, cota intacta, lista some | prefs + telas conferidas |
| Troca: escrever | dias 31/10 ↔ 03/11 → 60 s + frase | `T\|2026-10-31\|2026-11-03`, mesmo dia de criação não consome de novo | dump de prefs |
| Troca: recusas | mesma data; data válida depois de cancelar | `Swap dates must be different` na hora; CANCEL após atrito aberto não escreve nem consome | diálogo + dump |
| Pausa × ajuste | pausa 05–06/11 criada (sem falso-positivo); ajuste em 06/11 | pausa salva de primeira; `That date is inside the planned pause` | telas conferidas |
| Pausa sobre ajuste | pausa 31/10–03/11 com swap 31/10 ↔ 03/11 | `The pause would cover a day adjustment — remove it first` | diálogo de erro |
| Home: marcas | ajuste hoje; swap hoje↔amanhã | `estudo · until 23:59 · adjusted` / `· swapped` | fotos da home |
| Ajuste: expiração e alarme | ajuste amanhã + expirados injetados; reboot de prefs (force-stop) | expirados podados, ajuste mantido, `FRONTEIRA` exata 23:59, home normal | `dumpsys alarm` + dump |
| Skip sobre rotina | linha da home → 60 s + `pular hoje` | `skipped today` + chave `2026-10-30\|\|00:00-23:59\|estudo` | foto + dump |
| Rotina: importação (JVM) | válida, malformada, expirada, na pausa, cotas | mantém / descarta linha / descarta / descarta / normaliza | 6 testes verdes |

Todos da Fase 3 em **30/10/2026**, fuso `America/Sao_Paulo`, bateria fraca mas
carregando. Reboot físico não executado: o caminho de boot é o mesmo
`reconciliar()` do force-stop (verificado 4×) e o receiver não foi tocado;
fica para rotina.

### Limitações conhecidas

- Sem Shizuku e sem o guard, o bloco **só esconde** os apps; o aviso parcial
  aparece na home e na tela de rotinas.
- O guard de acessibilidade devolve para a home, mas não mata o app.
- Com o Shizuku parado após um reboot, um app suspenso continua suspenso com o
  registro até o Shizuku voltar; a pendência fica visível.
- O caminho do bloco **terminando durante o boot** não foi executado; o caminho
  testado foi o bloco ainda ativo depois do reboot.
- Corrigido em 29/10/2026: a tela de rotinas mantinha `1 apps are still
  suspended` logo depois de desligar, porque lia o status antes da liberação
  assíncrona terminar e nada atualizava depois. Agora a tela recarrega quando o
  passe termina (`Modo.atualizar` com callback na main thread).
- A home pode mostrar o aviso de DND um tique depois da reafirmação, pelo mesmo
  motivo (aplicação assíncrona).

### Riscos em aberto

- **Persistência do `pm suspend` no reboot.** Neste aparelho a suspensão
  sobreviveu ao reboot e a reconciliação rodou. Se uma ROM limpar a suspensão, o
  pior caso é o app voltar a ser suspenso no arranque; se o Shizuku estiver
  parado, ele fica suspenso com o registro até o Shizuku voltar.
- **Alarme exato no target 37.** Aqui `SCHEDULE_EXACT_ALARM` veio concedido. Se
  vier negado, o plano cai para alarme inexato e a tela avisa; o atraso possível
  é o custo, não a perda do bloco.
- **`MATCH_SUSPENDED` em ROMs Samsung.** O SDK público não expõe a flag; a lista
  usa flags 0 mais o fallback de `suspensos.txt`. Neste aparelho a One UI ainda
  lista o app suspenso, mas abrir cai nas Configurações ou em
  `SuspendedAppActivity`; uma ROM que esconda o app da consulta depende só do
  fallback.
- **Status na main thread.** A leitura de `suspensos.txt` e o `pingBinder` são
  pequenos e acontecem no tique de minuto; se aparecer engasgo, o próximo passo
  é calcular fora da main e publicar na home.

---

## 4. Bugs encontrados e corrigidos

1. **Estado do DND vivia nas prefs** — importar configurações substitui o arquivo
   inteiro e apagava "o que eu apliquei", deixando o telefone mudo sem caminho
   de volta. Corrigido com `ModoEstado` em arquivo próprio, gravado antes da
   chamada ao sistema.
2. **Plural** — `1 blocks` virou `1 block`.
3. **Skip nunca casava** — o parser antigo tratava a data inicial da chave como
   prefixo de validade e a removia, então o skip não batia com a ocorrência. A
   chave agora chega inteira ao motor; a data inicial limita o skip à ocorrência
   e cobre a madrugada.
4. **Boot id instável** — `relógio de parede - uptime` varia alguns
   milissegundos dentro do mesmo boot; o registro era lido como "de um boot
   anterior" e o aviso de DND sumia. Trocado por `Settings.Global.BOOT_COUNT`
   (0 = desconhecido), com teste primeiro (`ModoEstadoTest`) e correção depois.

---

## 5. Estado do aparelho de teste — limpo

- Prefs restauradas byte a byte (baseline `rotinas` vazia, sem chaves de fase).
- DND em **1** (normal); `zen_mode` sem resíduo de teste.
- Brawl Stars `suspended=false`; `suspensos.txt` e `modo_aplicado.txt` ausentes.
- Shizuku rodando (ligou durante a Fase 3); guard de acessibilidade desligado.
- Fuso em `America/Sao_Paulo` com `auto_time_zone=1`; boot count 224 (sem
  reboot na Fase 3).
- Home sem linha de rotina.
- Permissões que ficaram: acesso ao Não Perturbe (necessário para a feature) e
  alarme exato. `POST_NOTIFICATIONS` foi revogada após os testes de notificação.

---

## 6. O que falta

- [x] **Fase 2** — pausa planejada, rotina de pausa, extensões, cooldown e travas (29/10/2026, verificado no aparelho).
- [x] **Fase 3** — alteração de rotina com 60 s + frase + cota 2/6, ajuste
  temporário, troca de dia, marcas na home (30/10/2026, verificado no aparelho).
- [ ] **Fase 4** — grade semanal.
- [x] **Limpeza (Task 20)** — shims, strings sem uso e `SaidaDoBloco.java`
  (sem chamador) removidos; grep de shims vazio; gate final verde com 228 testes.
- [x] **Contagem cosmética (29/10/2026)** — a tela de rotinas mantinha a contagem
  de suspensos depois de desligar; corrigida com refresh pós-passe e verificada
  no aparelho. Resta só o aviso de DND da home, que pode atrasar um tique.
- [ ] **README e `docs/notas-tecnicas.md`** — a feature ainda não aparece neles.
- [x] **Commit local** — Fases 1, 2 e 3 em commits locais, sem push.

---

## 7. Como testar à mão

1. Configurações → **Routines** → escrever um bloco e uma rotina cobrindo o
   horário de agora.
2. Conceder o acesso ao Não Perturbe pela linha do quadro de status. Para
   suspender de verdade, iniciar o Shizuku; sem ele, ligar o guard de
   acessibilidade.
3. Voltar para a home: a linha do bloco aparece abaixo do relógio.
4. Tentar desligar o DND na barra de notificações: no próximo minuto ele volta e
   a home avisa.
5. Tentar abrir o app escondido pela busca, pelos favoritos, pelos recentes e por
   outro launcher.
6. Tocar na linha do bloco → esperar 60 s → digitar `pular hoje` → o telefone
   volta ao normal até o próximo bloco; o texto não muda.
7. Na tela de rotinas, desligar o switch → esperar 60 s → digitar
   `desligar rotinas` → tudo é devolvido e o texto continua guardado.

---

## 8. Correções guiadas (G1–G8) — 03/11/2026, SM-M526B

### Gate

- `gradle :app:testDebugUnitTest` — **356 testes, 0 falhas, 0 erros, 0 pulados** (36 suítes).
- `gradle :app:assembleDebug` — SUCCESS; `git diff --check` limpo.

### Verificação no aparelho

Tudo foi feito pelos caminhos do app (nenhuma pref editada à mão). Idioma:
telas e diálogos novos em inglês; dias (`seg`…`dom`), DatePickers do sistema e
frases de atrito (`mudar rotina`, `pular hoje`, `desligar rotinas`) em
português, conforme a regra do projeto.

| Meta | Feito | Observado |
|------|-------|-----------|
| G1 requisitos colapsados | tocar `Requirements: full` | expande as 5 linhas (DND Granted, Exact alarms Allowed, Shizuku Running, Accessibility guard Off, Enforcement Full); outro toque recolhe |
| G2 criar bloco | `New block` | editor abre vazio (nome vazio, `does not touch it`); bloco `Gate` (total silence) criado e listado (`not used`); bloco novo sem uso não consome cota (0/3); vai para o rascunho da meia-noite |
| G3 assistente + revisão + export + import | fluxo completo | 4 passos (Blocks → Normal → Pause → Review); linha de rotina por seletores (dias `seg`…`dom`, relógios, spinner de bloco); revisão só estrutura (blocos, normal `seg`/`ter`, pausa, `1 day changes`, cotas); `Export file` escreve o backup inteiro (`nothing-launcher (2).txt`, 1,07 KB); Configurações só tem Import; round-trip preserva tudo (o import descarta o rascunho por regra do app) |
| G4 skip | sem e com ocorrência | sem ocorrência ativa não há linha `Skip today`; com ocorrência (`ter` 13:00–16:00) a linha aparece; 60 s + `pular hoje` → `Skipped for this occurrence`, DND volta ao normal (`zen_mode` 0); a linha some depois de pular |
| G5 temporário | `Change this day` → ter 03/11 → 13:55–15:00 Detour | `The change applies right away`; entra em `Day changes` na hora; cota 1/2 → 2/2 (primeiro gasto do dia; o resto do dia sai de graça) |
| G5 permanente | qua 04/11 → 08:00–12:00 + `Also repeat weekly` | `The new schedule takes over tomorrow at 00:00`; não cria linha em `Day changes` (vira regra semanal via rascunho: `Pending` 1 → 2 entradas); rascunho descartado depois pela UI |
| G5 swap | seg 09/11 ↔ qua 04/11 | validação passa (só `seg` tem entradas) → 60 s + `mudar rotina` → `Day changes: 09/11/2026 ↔ 04/11/2026`; removido depois por `Remove` (sem atrito) |
| G5 pré-filtros | lista de dias + DatePicker | dia com ajuste marcado (`ter 03/11 · already changed`); data na pausa recusa (`That date is inside the planned pause`); limite de +30d no DatePicker (código; `Adjustments reach 30 days ahead at most`) |
| G6 pausa no vazio | import de backup com texto vazio → `Plan a pause` (15–17/11) | `No blocks yet — create blocks first` → `Create blocks first` abre o assistente em Blocks; após criar bloco + entrada (60 s + frase), a pausa mostra `Starts 15/11/2026`, `Ends 17/11/2026` — as datas sobreviveram ao desvio |
| G7 tail-swap | swap dom 08/11 ↔ seg 09/11 com pausa 10–12/11 | `Those dates must stay outside the planned pause.` antes de qualquer espera (a cauda de 09/11 toca 10/11) |
| G7 swap vazio | qua 04/11 ↔ qui 05/11 (ambos vazios) | `Both days are empty — nothing to swap.` antes de qualquer espera |
| G7 block com rotinas off | desligar (60 s + `desligar rotinas`) → editar Detour | confirmação adapta (`The block will apply now.`); aplica na hora, sem painel de rascunho; religar é direto |
| G7 cota × orçamento | `cotaVenceOrcamentoQuandoOsDoisEsgotam` (JVM, verde) | no aparelho não é reproduzível no mesmo dia: o segundo gasto do dia sai de graça, e esgotar 2/6 + 6/6 exigiria 3 semanas; a mensagem de cota semanal de blocos foi verificada na Task 6 |
| G7 Shizuku ausente | diálogo `rotinas_shizuku_ajuda` + link releases | não aberto no aparelho (Shizuku rodando, `pid 31453`); caminho de código inalterado desde a Task 4 (só reword), verificado em compilação |
| G7 `rotinas_hint` | grep | string morta ausente; só o padding `rotinas_hint_padding` permanece (é o uso válido) |
| G8 fix-pass | regressão | suíte verde inclui os testes do fix-pass (cota 2/6 em ajuste/troca, cauda só na data principal, filtro A\|D + T\|D); nenhum comportamento mudou no aparelho |

Limitação observada (achado estrutural da Task 7, confirmado aqui): o ajuste
temporário aplica na hora nas visões do dia, mas o enforcement segue a rotina
normal — com só o ajuste 13:55–15:00 ativo, a linha `Skip today` não apareceu;
apareceu depois que a entrada equivalente entrou na rotina normal. Ajustes não
dirigem `liberados`/`escondidos`.

### Estado final do aparelho

- 1 bloco (`Detour`, total silence); rotina normal só `seg 08:00-12:00`;
  rotinas ligadas; sem rascunho, sem pausa, sem ajustes, sem skip; `zen_mode` 0.
- Resíduo temporal (sem caminho de limpeza na UI): cota de rotina 2/2 na semana
  (gastos de 02/11 e 03/11, reseta 09/11) e cota de blocos 1/3 (edições do
  `Detour` em 03/11).
- Arquivos de export do gate (`nothing-launcher (1).txt`, `(2).txt`) e o
  `zero-blocks.txt` removidos de `Downloads`; só ficou o que já estava lá.

---

## 9. Fixes certos (G1–G8) — 04/11/2026, SM-M526B

Spec irmã do novo modelo (`2026-11-04-novo-modelo-rotinas-design.md`): aqui só
polimento — UI, navegação, animação e texto. Nada muda cotas, atrito,
precedências ou import/export.

### Gate

- `gradle :app:testDebugUnitTest` — **365 testes, 0 falhas, 0 erros, 0 pulados** (38 suítes).
- `gradle :app:assembleDebug` — SUCCESS; `git diff --check` limpo.

### O que mudou

- G1: com rotinas desligadas, nenhuma linha de aviso na home nem nas rotinas
  (a tela não anuncia ausência).
- G2: linha `Recent apps` das Configurações de gesto com alvo +8dp; retorno aos
  recentes zera deslocamento/alfa na hora (sem delay entre gestos).
- G3: toggle `Animations` nas Configurações (padrão: ligadas); desligado pula
  `SlideAnimation` (busca e recentes fecham/abrem na hora).
- G4: busca com um resultado só e sem scroll interno (`ScrollView` → container
  fixo; `scrollTo` removido); paleta auditada — `ThemeHelper.current()` já
  resolve a face dia/noite por combo (sem mudança de cor).
- G5: long-press no bloco abre excluir (livre se sem uso; em uso: trocar por
  outro bloco com 30 s + frase + 1 da cota, ou excluir mesmo assim com as
  entradas junto para o texto continuar válido); renomear no editor do bloco
  (move as entradas, segue edição de bloco).
- G6: atrito em inglês (`skip today`, `change routine`, `turn off routines`);
  frase fantasma fraca atrás do digitado; variante de 30 s (`abrir30s`).
- G7: prévia só de hoje nas rotinas; botão `View routine` abre a semana
  seg–dom inteira (navegação por dia removida).
- G8: tela própria `RotinasPausaActivity` (datas sem atrito; estender mantém a
  espera severa); seção de pausa nas rotinas virou estado + porta de entrada.

### Verificação no aparelho

Automatizada (04/11, ADB): home sem `routines off`/`desligadas` com rotinas
off; linha `Animations` presente nas Configurações; busca sem nó rolável;
nenhuma frase PT de atrito visível; home e recentes abrem sem crash após cada
task. Passagem manual pendente (fluxos com espera/frase e gestos longos): G2
margem + fluidez com gesto duplo, G4 combos incluindo 10 com `cal`, G5
trocar/excluir/renomear em uso, G6 fantasma + contagens 30/60 s, G7 semana de
7 dias, G8 planejar sem espera + estender com espera.
