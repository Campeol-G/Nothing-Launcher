# Gestos: animação de duas telas e configuração de verdade

## Objetivo

Refazer o gesto lateral e o gesto vertical de abrir telas para que:

1. a tela atual acompanhe o dedo, 1:1, sem sumir e sem deixar só o fundo;
2. a tela de destino entre junto, como um pager de duas telas;
3. inverter o dedo cancele o gesto e traga a tela atual de volta;
4. abrir recentes e busca respeite uma preferência de direção;
5. "Gestos" seja uma opção pai, com as duas ações como filhas.

## Causas encontradas na tentativa anterior

- `progress = sideTravel / minTravel` era multiplicado pela largura. O limiar é
  8% da largura, então no limite o `translationX` já era a tela inteira: segurar
  o dedo mostrava apenas o fundo da janela.
- `sairParaOLadoCoordenado` aplicava `alpha(0)` na raiz; o `onResume` só voltava
  `translationX`, então a tela podia voltar transparente.
- O cancelamento só acontecia ao cruzar a origem e podia rearmar o gesto no
  mesmo toque.
- `DIRECTION_LEFT = 2` e `DIRECTION_RIGHT = -2` como máscara: `2 & -2 != 0`,
  então "só esquerda" e "só direita" liberavam as duas.
- A preferência da busca era lida na `SearchActivity` para decidir como fechar,
  não na `HomeActivity` para decidir como abrir. `BOTH` caía em `DOWN`.
- "Gestos" era só um cabeçalho de seção; as duas linhas ficavam soltas.

## Comportamento decidido

### Durante o arrasto

- A raiz da tela atual é traduzida pelo deslocamento atual do dedo, não por uma
  fração do limiar.
- A tela de destino é um preview real, inflado com o mesmo layout e o mesmo
  tema, colocado atrás da raiz atual. Ele entra pelo lado oposto ao da saída.
- Home → recentes, Home → busca e busca → recentes usam esse pager.
- O preview é criado no `onCreate` e reutilizado; o começo do arrasto não infla
  layout nenhum.
- Se o dedo voltar e cruzar a origem, o gesto é cancelado e travado até soltar.
  O preview volta e some. Um novo toque começa o gesto do outro lado.

### Ao completar

- O pager termina de animar até a tela de destino ficar inteira.
- Só então a activity real é iniciada, com `overridePendingTransition(0, 0)` e
  sem a animação de entrada própria.
- O preview continua na árvore até a nova janela cobrir a antiga; no retorno,
  `onResume` limpa tradução, alpha e preview.
- Fechar busca e recentes continua sendo um slide de saída da tela atual, com a
  tela de baixo aparecendo. Não há preview de Home: o destino já está atrás.

### Configuração

- Recentes: esquerda, direita ou ambas. Padrão: ambas.
- Busca: cima, baixo ou ambas. Padrão: cima (preserva o comportamento atual).
- A preferência de recentes vale para Home, busca, configurações e a própria
  tela de gestos. A de busca vale para Home.
- Fechar busca (baixo) e fechar recentes (lateral nos dois sentidos ou baixo)
  não depende da preferência de abertura: fechar nunca fica preso.
- "Gestos" é uma linha pai em Configurações, com resumo dos valores atuais, que
  abre `GestureSettingsActivity`. As ações são linhas filhas nessa tela.
- Mudar a preferência e voltar para a Home recria a Home (a assinatura de
  preferências inclui os gestos), então a direção nova vale na hora.

## Desenho técnico

### Estado do gesto (`EdgeGestureLayout`)

- Uma trava de eixo por toque: `NONE`, `HORIZONTAL` ou `VERTICAL`. Depois de
  assumir um eixo, o outro não assume mais até o `UP`.
- O deslocamento é o atual, não o máximo já percorrido. Voltar reduz o
  progresso.
- O listener recebe `start`, `progress(distância em px)`, `cancel` e `complete`.
- Direções permitidas são dois booleanos por eixo (`allowLeft/Right`,
  `allowUp/Down`), sem máscara de bits.
- O portão da lista é reavaliado a cada `MOVE`, agora para a direção que o dedo
  está tomando (para baixo, a lista precisa estar no topo).

### Transição (`ScreenTransition`)

- Recebe a raiz atual e o host de preview atrás dela.
- `begin(axis, direction, preview)`: adiciona o preview se preciso, esconde os
  outros, posiciona o preview fora da tela do lado oposto.
- `update(distance)`: traduz atual e preview em 1:1, com o sinal calculado por
  `SlideTransitionMath` (puro e testado).
- `cancel`: anima os dois de volta e esconde o preview.
- `complete`: anima os dois até o fim e chama o `Runnable` que inicia a activity.
- Nunca usa alpha na tela atual.

### Previews (`ScreenPreview`)

- Busca: infla `activity_search.xml`, aplica o tema de busca, deixa o campo sem
  foco/teclado e mostra a dica inicial.
- Recentes: infla `activity_recent_apps.xml`, aplica o tema da Home, usa o cache
  de `RecentAppsSource` e um `RecentListAdapter` sem callback.
- A raiz do preview recebe `id = NO_ID` para não roubar o `findViewById(R.id.root)`
  da activity. Os previews são criados depois de todos os `findViewById`.
- O `RecentAppsSource` ganha leitura síncrona do último cache, para o preview
  nascer com a última lista conhecida.

### Configuração (`GestureSettings`)

- Enums puros `Horizontal { LEFT, RIGHT, BOTH }` e
  `Vertical { UP, DOWN, BOTH }`, com chave textual estável.
- `Prefs` passa a devolver/gravar esses enums.
- `RecentsGesture` e `SearchGesture` concentram o binding e leem a preferência.
- A tela filha usa `SettingsUi` (extraído da `SettingsActivity`) para as linhas
  e o diálogo de escolha única.

## Arquivos principais

- `EdgeGestureLayout.java`: reescrita da máquina de estados.
- `SlideTransitionMath.java`, `ScreenTransition.java`: matemática e animação.
- `ScreenPreview.java`: previews de busca e recentes.
- `RecentsGesture.java`, `SearchGesture.java`: binding único por ação.
- `GestureSettings.java`: enums e regras de direção.
- `Prefs.java`: persistência dos enums.
- `settings/GestureSettingsActivity.java`: tela filha.
- `settings/SettingsUi.java`: linhas/diálogos compartilhados.
- `HomeActivity`, `SearchActivity`, `RecentAppsActivity`, `SettingsActivity`:
  uso dos novos bindings e limpeza no resume.
- `activity_home.xml`, `activity_search.xml`, `activity_settings.xml`,
  `activity_gesture_settings.xml`: wrapper com `preview_host`.
- `AndroidManifest.xml`, `strings.xml`: nova activity e textos.

## Testes

- `GestureSettingsTest`: parse, defaults e permissões de direção.
- `SlideTransitionMathTest`: sinal da tela atual e do preview nos quatro sentidos.
- `SideGesturePolicyTest`: mantém a trava de eixo e o limiar; adiciona o caso de
  deslocamento atual reduzido.
- Verificação manual no aparelho: gesto curto, gesto completo, inverter no meio,
  mudar cada preferência e repetir; conferir que a Home volta com relógio,
  data e apps visíveis.

## Fora de escopo

- Preview de Home ao fechar busca/recentes.
- Mudar a arquitetura de activities para uma activity única.
- Configurar o gesto de fechar separadamente.
