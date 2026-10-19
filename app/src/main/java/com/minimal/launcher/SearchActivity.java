package com.minimal.launcher;

import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppMenu;
import com.minimal.launcher.apps.AppRepository;

import java.util.List;

/**
 * Busca por qualquer app instalado, com um único resultado por vez: o app que
 * melhor responde ao texto, mais a contagem dos que ficaram de fora. O
 * ranqueamento é o do enter, por isso "tk" acha TikTok.
 */
public final class SearchActivity extends AppCompatActivity implements AppMenu.Listener {

    private EdgeGestureLayout root;
    private View searchBar;
    private EditText search;
    private View resultBlock;
    private TextView result;
    private TextView more;
    private TextView emptyHint;
    private TextView footer;

    /** O app que o resultado atual representa. Fonte de verdade do clique. */
    @Nullable
    private AppEntry match;

    /**
     * Qual consulta o resultado na tela responde. A busca é assíncrona: a
     * resposta de "tk" pode chegar depois da de "tikt", e o número descarta a
     * velha em vez de sobrescrever o que o usuário vê agora.
     */
    private int queryToken;

    /** A activity está em primeiro plano? Só interessa quando o teclado some. */
    private boolean resumed;

    /** O teclado já esteve visível nesta tela? Antes disso, ele não "sumiu". */
    private boolean keyboardSeen;
    /** A tela já está saindo. Dois caminhos podem pedir a saída quase juntos. */
    private boolean saindo;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        root = findViewById(R.id.root);
        searchBar = findViewById(R.id.search_bar_container);
        search = findViewById(R.id.search);
        resultBlock = findViewById(R.id.search_result_block);
        result = findViewById(R.id.search_result);
        more = findViewById(R.id.search_more);
        emptyHint = findViewById(R.id.search_empty_hint);
        footer = findViewById(R.id.search_footer);

        // O teclado é precondição da tela: ela precisa saber quando ele sai.
        aplicarInsets();
        ThemeHelper.applySystemBars(this);

        int foreground = ThemeHelper.getSearchForegroundColor(this);
        int subdued = ThemeHelper.getSearchPlaceholderColor(this);

        ThemeHelper.paint(this, root, true);

        // A tela sobe de baixo, como uma gaveta; sem isto aparecia no meio do gesto. A rotação não repete a animação.
        if (savedInstanceState == null) {
            SlideAnimation.entrarDeBaixo(root);
        }

        searchBar.setBackground(ThemeHelper.createRoundedRectDrawable(this,
                ThemeHelper.getSearchBackgroundColor(this),
                ThemeHelper.getSearchBarBorderColor(this)));

        float scale = LauncherUtils.getFontScale(this);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.search_size) * scale);
        result.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.search_result_size) * scale);
        emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.search_size) * scale);
        more.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_summary_size) * scale);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_summary_size) * scale);

        // A barra tem cores próprias: as pintadas pela árvore não valem aqui.
        search.setTextColor(foreground);
        search.setHintTextColor(subdued);
        search.setTypeface(FontCombo.getSearchFont(this));
        result.setTypeface(FontCombo.getTitleFont(this));
        emptyHint.setTypeface(FontCombo.getInterfaceFont(this));
        more.setTypeface(FontCombo.getInterfaceFont(this));
        footer.setTypeface(FontCombo.getInterfaceFont(this));

        // O contador e o rodapé são informação secundária: recuam sem sumir.
        more.setTextColor(subdued);
        footer.setTextColor(subdued);
        footer.setAlpha(0.55f);

        // Para baixo fecha a busca: a gaveta de notificações abre pela borda superior; a faixa do sistema é do arrasto para cima, que disputa o home.
        root.setEdgeGesture(EdgeGestureLayout.DIRECTION_DOWN, null, this::fecharDeslizando);

        // O voltar do sistema passa pelo mesmo caminho, com a animação.
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        fecharDeslizando();
                    }
                });

        // Aqui o horizontal abre os recentes: o arrasto para trás, que fecharia a busca, vira abrir. Fechar fica com o voltar e o gesto de descer.
        LauncherUtils.bindRecentAppsGesture(root);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                update(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        search.setOnEditorActionListener((view, actionId, event) -> {
            boolean imeGo = actionId == EditorInfo.IME_ACTION_GO;
            boolean hardwareGo = event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (imeGo || hardwareGo) {
                launchMatch();
                return true;
            }
            return false;
        });

        result.setOnClickListener(v -> launchMatch());
        result.setOnLongClickListener(v -> {
            AppEntry current = match;
            if (current != null) {
                AppMenu.show(this, current, this, LauncherUtils.getMaxFavorites(this));
            }
            return true;
        });

        update("");
    }

    /**
     * Os insets da tela, incluindo o espaço do teclado quando a paisagem pede.
     * Não é recriada ao girar: o recálculo com a orientação nova fica no
     * onConfigurationChanged.
     */
    private void aplicarInsets() {
        // Na paisagem o teclado cobre quase a tela e o resultado cairia atrás dele. No vertical sobra sala, e o desenho atual é o que se quer.
        boolean paisagem = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        ThemeHelper.applyInsets(this, root, 26, 22, 10,
                this::onKeyboardVisibilityChanged, paisagem);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Só os insets dependem da orientação aqui. A tipografia não: ela mede a borda mais longa, igual nos dois sentidos.
        aplicarInsets();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        focusSearchAndShowKeyboard();
    }

    @Override
    protected void onPause() {
        resumed = false;
        // Sem fechar o teclado, os recentes aparecem por cima da tela nova — o pior num launcher, de fundo sólido.
        hideKeyboard();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // A janela nem sempre tem foco no primeiro onResume, e o showSoftInput pedido antes é descartado: repetir aqui faz o teclado abrir.
        if (hasFocus) {
            focusSearchAndShowKeyboard();
        }
    }

    /**
     * Busca focada e teclado aberto. O postDelayed de 200ms "para a janela
     * assentar" custava 200ms a cada troca de app; o teclado é pedido de
     * imediato e repetido no primeiro desenho, quando a janela já está pronta.
     */
    private void focusSearchAndShowKeyboard() {
        search.requestFocus();
        showKeyboard();
        search.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    private boolean done;

                    @Override
                    public void onGlobalLayout() {
                        if (done || isFinishing() || isDestroyed()) {
                            return;
                        }
                        done = true;
                        showKeyboard();
                        search.getViewTreeObserver()
                                .removeOnGlobalLayoutListener(this);
                    }
                });
    }

    /**
     * Pede o teclado, sempre. Causa do teclado não subir junto: o pedido era
     * guardado por imm.isActive(view), que responde true quando a activity já
     * é servida pela IME, mesmo com o teclado escondido.
     */
    private void showKeyboard() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) {
            imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /**
     * Fecha o teclado. Separado de showKeyboard porque os dois lados andam
     * juntos: a tela abre com o teclado e fecha sem ele, por qualquer saída.
     */
    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null && search != null) {
            imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    // ------------------------------------------------------------- teclado

    /**
     * O teclado sumiu: a tela vai embora junto, seja no gesto de descer, seja
     * no botão voltar. Só fecha se o teclado já esteve visível e a activity tem
     * foco, senão abrir um app fecharia a busca.
     */
    private void onKeyboardVisibilityChanged(boolean visible) {
        if (visible) {
            keyboardSeen = true;
            return;
        }
        if (!keyboardSeen || !resumed || !hasWindowFocus()) {
            return;
        }
        fecharDeslizando();
    }

    /**
     * Fecha a tela descendo, e só então fechando de verdade: a animação tem
     * que ser a última coisa antes do finish, senão o Android corta a tela. A
     * guarda existe porque voltar e o sumiço do teclado pedem a saída juntos.
     */
    private void fecharDeslizando() {
        if (saindo) {
            return;
        }
        saindo = true;
        SlideAnimation.sairParaBaixo(root, this::finish);
    }

    // -------------------------------------------------------------- resultado

    /**
     * Pede o resultado para o texto atual. A busca é assíncrona: ler todos os
     * apps instalados custa meio segundo, e na main thread a primeira tecla
     * ficava esperando. A resposta só vale se ainda for a consulta atual.
     */
    private void update(@NonNull String query) {
        int token = ++queryToken;
        AppRepository.get(this).searchAsync(query, matches -> {
            if (token != queryToken || isFinishing() || isDestroyed()) {
                return;
            }
            show(matches);
        });
    }

    /** Desenha o resultado ranqueado: um app e a contagem do que ficou de fora. */
    private void show(@NonNull List<AppEntry> matches) {
        if (matches.isEmpty()) {
            match = null;
            resultBlock.setVisibility(View.GONE);
            emptyHint.setVisibility(View.VISIBLE);
            emptyHint.setText(TextUtils.isEmpty(search.getText())
                    ? getString(R.string.search_idle_hint)
                    : getString(R.string.search_no_results));
            return;
        }

        match = matches.get(0);
        emptyHint.setVisibility(View.GONE);
        resultBlock.setVisibility(View.VISIBLE);
        result.setText(match.label);

        int others = matches.size() - 1;
        if (others == 0) {
            more.setVisibility(View.GONE);
        } else {
            // A linha "+N outros" conta o resto; sem ela a busca pareceria quebrada.
            more.setVisibility(View.VISIBLE);
            more.setText(others == 1
                    ? getString(R.string.search_more_one)
                    : getString(R.string.search_more_many, others));
        }
    }

    /** Abre o app que a tela está mostrando. */
    private void launchMatch() {
        if (match != null) {
            match.launch(this);
        }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public void onFavoritesChanged() {
        // O resultado exibido continua valendo; só muda o que o menu mostra.
    }

    @Override
    public void onMenuDismissed() {
    }
}
