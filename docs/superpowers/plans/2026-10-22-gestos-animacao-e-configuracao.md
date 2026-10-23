# Gestos: animação de duas telas e configuração — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fazer o gesto acompanhar o dedo com a tela de destino entrando junto, permitir cancelar invertendo o dedo, e transformar "Gestos" em uma opção pai com direções que funcionam.

**Architecture:** O gesto move a raiz da activity e um preview da tela de destino, ambos em 1:1, dentro da mesma janela. Ao completar, o preview fica no lugar e a activity real é aberta sem animação de entrada. A configuração vira enums puros e um binding único (`RecentsGesture`/`SearchGesture`).

**Tech Stack:** Android/Java 17, AppCompat, RecyclerView, JUnit 4. Sem dependências novas.

**Spec:** `docs/superpowers/specs/2026-10-22-gestos-animacao-e-configuracao-design.md`

## Global Constraints

- Não adicionar dependências.
- Comentários em português, curtos, respondendo "por quê".
- A tela atual nunca recebe `alpha(0)` no caminho de abertura.
- `onResume` das telas que usam transição limpa tradução, alpha e preview, exceto na primeira entrada com animação própria.
- Nenhuma opção de configuração pode ser decorativa.
- Testes puros com JUnit; verificação manual no aparelho de teste.

## Review Focus

- Inverter o dedo no meio do pager e soltar antes da origem: a tela atual precisa voltar inteira.
- Segurar o dedo além do limiar: não pode aparecer só o fundo.
- Sair de recentes/busca e voltar: relógio, data e apps precisam estar visíveis.
- Gesto na direção desativada: nada abre; na direção ativada, abre.
- Mudar a preferência e voltar para a Home: a direção nova vale sem reiniciar o app.

---

### Task 1: Modelo de configuração e persistência

**Files:**
- Create: `app/src/main/java/com/minimal/launcher/GestureSettings.java`
- Modify: `app/src/main/java/com/minimal/launcher/Prefs.java`
- Test: `app/src/test/java/com/minimal/launcher/GestureSettingsTest.java`

**Interfaces:**
- Produces:
  - `GestureSettings.Horizontal { LEFT("left"), RIGHT("right"), BOTH("both") }`
  - `GestureSettings.Vertical { UP("up"), DOWN("down"), BOTH("both") }`
  - `Horizontal.fromKey(String)`, `Vertical.fromKey(String)`
  - `boolean allowsLeft()`, `allowsRight()`, `allowsUp()`, `allowsDown()`
  - `Prefs.getGestureRecents(): Horizontal`, `setGestureRecents(Horizontal)`
  - `Prefs.getGestureSearch(): Vertical`, `setGestureSearch(Vertical)`

- [ ] **Step 1: Write failing tests** for parse, defaults (`BOTH` recents, `UP` search) and allowed directions.
- [ ] **Step 2: Run `gradle test --tests com.minimal.launcher.GestureSettingsTest` and see it fail.**
- [ ] **Step 3: Implement the enums, parsing and Prefs accessors.**
- [ ] **Step 4: Run the test and see it pass.**
- [ ] **Step 5: Commit** (`feat(gestos): modelo de direcao configuravel`).

### Task 2: Matemática da transição

**Files:**
- Create: `app/src/main/java/com/minimal/launcher/SlideTransitionMath.java`
- Test: `app/src/test/java/com/minimal/launcher/SlideTransitionMathTest.java`

**Interfaces:**
- Produces:
  - `float currentTranslation(int direction, float distance)`
  - `float previewTranslation(int direction, float distance, float size)`

Regra: `RIGHT` → atual `+distance`, preview `distance - size`; `LEFT` → atual `-distance`, preview `size - distance`; `UP` → atual `-distance`, preview `size - distance`; `DOWN` → atual `+distance`, preview `distance - size`.

- [ ] **Step 1: Write failing tests for the four directions.**
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement the pure math.**
- [ ] **Step 4: Run them and see them pass.**
- [ ] **Step 5: Commit** (`feat(gestos): matematica do pager de duas telas`).

### Task 3: Reescrever a máquina de estados do gesto

**Files:**
- Modify: `app/src/main/java/com/minimal/launcher/EdgeGestureLayout.java`
- Modify: `app/src/main/java/com/minimal/launcher/SideGesturePolicy.java` (se necessário)
- Test: `app/src/test/java/com/minimal/launcher/SideGesturePolicyTest.java`

**Interfaces:**
- Produces:
  - `interface OnGestureListener { onGestureStart(int); onGestureProgress(float, int); onGestureCancel(int); onGestureComplete(int); static simple(Runnable) }`
  - `setVerticalGesture(boolean allowUp, boolean allowDown, @Nullable View scrollChild, @Nullable OnGestureListener)`
  - `setSideGesture(boolean allowLeft, boolean allowRight, @Nullable OnGestureListener)`
  - Mantém `setSideGestureBlocker`, `setBottomGestureExclusion`, `setOnDoubleTapListener`.

Regras: eixo travado por toque; distância atual; cancelar ao cruzar a origem; `UP` abaixo do limiar cancela; nenhuma notificação duplicada.

- [ ] **Step 1: Ajustar/adicionar testes de política para distância atual e direções.**
- [ ] **Step 2: Rodar e ver o que falha.**
- [ ] **Step 3: Reescrever a máquina de estados.**
- [ ] **Step 4: Rodar os testes puros.**
- [ ] **Step 5: Commit** (`refactor(gestos): estado do arrasto com eixo e cancelamento`).

### Task 4: Transição e previews

**Files:**
- Create: `app/src/main/java/com/minimal/launcher/ScreenTransition.java`
- Create: `app/src/main/java/com/minimal/launcher/ScreenPreview.java`
- Create: `app/src/main/java/com/minimal/launcher/RecentsGesture.java`
- Create: `app/src/main/java/com/minimal/launcher/SearchGesture.java`
- Modify: `app/src/main/java/com/minimal/launcher/recents/RecentAppsSource.java`

**Interfaces:**
- `ScreenTransition(View current, ViewGroup previewHost)`
- `begin(int axis, int direction, View preview)`, `update(float distance)`, `cancel(@Nullable Runnable)`, `complete(@NonNull Runnable, @Nullable Runnable)`, `reset()`
- `ScreenPreview.search(AppCompatActivity): View`, `ScreenPreview.recents(AppCompatActivity): RecentsPreview` com `View root()` e `void refresh()`.
- `RecentsGesture(AppCompatActivity, EdgeGestureLayout, @Nullable ViewGroup previewHost)` com `bind()` e `reset()`.
- `SearchGesture(AppCompatActivity, EdgeGestureLayout, View scrollChild, ViewGroup previewHost)` com `bind()` e `reset()`.
- `RecentAppsSource.cachedEntries(): List<AppEntry>` e `cachedShizukuMissing(): boolean`.

- [ ] **Step 1: Implementar `ScreenTransition` usando `SlideTransitionMath`.**
- [ ] **Step 2: Implementar os previews de busca e recentes.**
- [ ] **Step 3: Implementar os bindings de gesto.**
- [ ] **Step 4: Compilar (`gradle assembleDebug`).**
- [ ] **Step 5: Commit** (`feat(gestos): preview da tela de destino durante o arrasto`).

### Task 5: Layouts com host de preview

**Files:**
- Modify: `app/src/main/res/layout/activity_home.xml`
- Modify: `app/src/main/res/layout/activity_search.xml`
- Modify: `app/src/main/res/layout/activity_settings.xml`
- Create: `app/src/main/res/layout/activity_gesture_settings.xml`

Cada layout vira `FrameLayout` com `preview_host` atrás e a raiz atual (`EdgeGestureLayout`) na frente. O preview root recebe `id = NO_ID` no runtime.

- [ ] **Step 1: Envolver os três layouts existentes.**
- [ ] **Step 2: Criar o layout da tela filha de gestos.**
- [ ] **Step 3: Compilar.**
- [ ] **Step 4: Commit** (`feat(gestos): host de preview nas telas`).

### Task 6: Integrar Home, busca e recentes

**Files:**
- Modify: `app/src/main/java/com/minimal/launcher/HomeActivity.java`
- Modify: `app/src/main/java/com/minimal/launcher/SearchActivity.java`
- Modify: `app/src/main/java/com/minimal/launcher/recents/RecentAppsActivity.java`
- Modify: `app/src/main/java/com/minimal/launcher/SlideAnimation.java`
- Modify: `app/src/main/java/com/minimal/launcher/LauncherUtils.java`

- Home: `RecentsGesture` + `SearchGesture`; `prefsSignature` inclui os gestos; `onResume` limpa transição/alpha; long-press da busca continua com animação normal.
- Busca: `RecentsGesture`; fecha para baixo sem alpha preso; `EXTRA_JA_ANIMADO` pula `entrarDeBaixo`; `onResume` limpa a transição depois da primeira entrada.
- Recentes: fecha lateral nos dois sentidos; `EXTRA_JA_ANIMADO` pula `animarEntrada`; `onResume` limpa tradução/alpha; descer fecha com animação.
- Remove `sairParaOLadoCoordenado` e `bindRecentAppsGesture`.

- [ ] **Step 1: Integrar Home.**
- [ ] **Step 2: Integrar busca.**
- [ ] **Step 3: Integrar recentes.**
- [ ] **Step 4: Compilar e rodar todos os testes.**
- [ ] **Step 5: Commit** (`feat(gestos): tela de destino entra junto com o arrasto`).

### Task 7: Configurações pai e filha

**Files:**
- Create: `app/src/main/java/com/minimal/launcher/settings/GestureSettingsActivity.java`
- Create: `app/src/main/java/com/minimal/launcher/settings/SettingsUi.java`
- Modify: `app/src/main/java/com/minimal/launcher/settings/SettingsActivity.java`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`

- `SettingsUi` extrai `option`, `toggle`, `label`, `ripple`, `chooseSingle` da `SettingsActivity`.
- `SettingsActivity`: linha pai "Gestos" com resumo `Recentes: … · Busca: …`; remove cabeçalho de seção e as linhas soltas; `onResume` atualiza o resumo e rebinda o gesto.
- `GestureSettingsActivity`: linhas "Apps recentes" e "Busca" com diálogos de três opções; dica de que fechar continua nos dois sentidos.
- Manifest: activity interna, `configChanges` completo.

- [ ] **Step 1: Extrair `SettingsUi`.**
- [ ] **Step 2: Criar a tela filha e os textos.**
- [ ] **Step 3: Trocar a seção solta pela linha pai.**
- [ ] **Step 4: Compilar e rodar todos os testes.**
- [ ] **Step 5: Commit** (`feat(configuracoes): gestos como opcao pai com direcoes`).

### Task 8: Verificação no aparelho

- [ ] **Step 1: `gradle test` e `gradle assembleDebug`.**
- [ ] **Step 2: Instalar com `adb install -r`.**
- [ ] **Step 3: Testar gesto curto, completo, invertido e segurado; conferir que a Home volta visível.**
- [ ] **Step 4: Testar cada preferência de recentes e busca; confirmar que a direção desativada não abre e a ativada abre.**
- [ ] **Step 5: Conferir a hierarquia de Configurações → Gestos → ação.**
- [ ] **Step 6: Commit final se houver ajuste.**

## Self-review

- Cobertura do spec: pager (Tasks 2–6), cancelamento (Task 3), configuração (Tasks 1 e 7), limpeza de alpha (Task 6), testes (Tasks 1–3).
- Sem dependências novas.
- Os tipos dos bindings e do modelo são os mesmos usados nas tasks seguintes.
- O caso de fechar recentes/busca com preview de Home ficou fora de escopo, documentado no spec.
