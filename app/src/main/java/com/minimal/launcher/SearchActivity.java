package com.minimal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ScrollView;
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

    /** A Home já mostrou o preview e a tela não deve entrar de baixo de novo. */
    private static final String EXTRA_JA_ANIMADO = "minimal.launcher/SEARCH_JA_ANIMADO";

    private EdgeGestureLayout root;
    private EditText search;
    private View resultBlock;
    private TextView result;
    private TextView more;
    private TextView emptyHint;
    private ScrollView resultScroll;
    private View resultContent;
    private RecentsGesture recentsGesture;
    private boolean primeiraEntrada = true;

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

    /** A tela já está no lugar: o preview da Home fez a animação de entrada. */
    @NonNull
    public static Intent intentAfterPreview(@NonNull Context context) {
        return new Intent(context, SearchActivity.class).putExtra(EXTRA_JA_ANIMADO, true);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        root = findViewById(R.id.root);
        search = findViewById(R.id.search);
        resultBlock = findViewById(R.id.search_result_block);
        result = findViewById(R.id.search_result);
        more = findViewById(R.id.search_more);
        emptyHint = findViewById(R.id.search_empty_hint);
        resultScroll = findViewById(R.id.search_result_scroll);
        resultContent = findViewById(R.id.search_result_content);

        // O teclado muda a altura da área do resultado; o ajuste fino de
        // posição precisa ser refeito depois que o layout assentar. O bloco
        // visível também avisa quando o texto o deixa mais alto ou mais baixo.
        resultScroll.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                 oldLeft, oldTop, oldRight, oldBottom) ->
                positionResult());
        View.OnLayoutChangeListener visibleLayout = (v, left, top, right, bottom,
                                                      oldLeft, oldTop, oldRight, oldBottom) ->
                positionResult();
        resultBlock.addOnLayoutChangeListener(visibleLayout);
        emptyHint.addOnLayoutChangeListener(visibleLayout);

        // O teclado é precondição da tela: ela precisa saber quando ele sai.
        aplicarInsets();
        ThemeHelper.applySystemBars(this);

        ThemeHelper.paint(this, root, true);
        SearchScreenStyle.apply(this, root);

        // A tela sobe de baixo, como uma gaveta; sem isto aparecia no meio do
        // gesto. O preview da Home já fez a entrada, então ele pula a animação.
        boolean jaAnimado = getIntent().getBooleanExtra(EXTRA_JA_ANIMADO, false);
        if (savedInstanceState == null && !jaAnimado) {
            SlideAnimation.entrarDeBaixo(root);
        }

        // Para baixo fecha a busca: a gaveta de notificações abre pela borda
        // superior; a faixa do sistema é do arrasto para cima, que disputa o home.
        root.setEdgeGesture(EdgeGestureLayout.DIRECTION_DOWN, resultScroll,
                EdgeGestureLayout.OnGestureListener.simple(this::fecharDeslizando));

        // O voltar do sistema passa pelo mesmo caminho, com a animação.
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        fecharDeslizando();
                    }
                });

        // Aqui o horizontal abre os recentes: o arrasto para trás, que fecharia
        // a busca, vira abrir. Fechar fica com o voltar e o gesto de descer.
        ViewGroup previewHost = findViewById(R.id.preview_host);
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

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
     * Os insets da tela, incluindo o espaço do teclado. Não é recriada ao
     * girar: o recálculo com a orientação nova fica no onConfigurationChanged.
     */
    private void aplicarInsets() {
        // O teclado cobre a tela nos dois sentidos; reservar só na paisagem
        // deixava o resultado atrás dele no retrato.
        ThemeHelper.applyInsets(this, root, 26, 22, 10,
                this::onKeyboardVisibilityChanged, true);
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
        if (primeiraEntrada) {
            // A primeira entrada pode estar animando (gaveta) ou já ter sido
            // feita pelo preview da Home. Limpar agora cortaria a animação.
            primeiraEntrada = false;
        } else {
            recentsGesture.bind();
            recentsGesture.reset();
            root.setAlpha(1f);
        }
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
        // O voltar pode chegar no meio de um arrasto lateral: sem limpar, a
        // saída vertical misturaria com o deslocamento horizontal e o preview.
        recentsGesture.reset();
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
            scheduleResultPosition();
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
        scheduleResultPosition();
    }

    /**
     * O resultado é único: ou o bloco do app, ou a dica. Os dois dividem a
     * mesma regra de posição, então só um precisa ser medido por vez.
     */
    private void scheduleResultPosition() {
        resultScroll.post(() -> {
            // Uma consulta nova começa do topo; o ScrollView só existe para o
            // caso extremo em que o conteúdo não cabe.
            resultScroll.scrollTo(0, 0);
            positionResult();
        });
    }

    /**
     * Põe o bloco visível o mais perto possível do centro da tela, mas acima
     * do teclado. A área de conteúdo cresce só quando o bloco não cabe; aí o
     * ScrollView assume e a translação fica em zero.
     */
    private void positionResult() {
        if (resultScroll == null || resultContent == null || root == null
                || isFinishing() || isDestroyed()) {
            return;
        }
        View visible = resultBlock.getVisibility() == View.VISIBLE
                ? resultBlock
                : emptyHint.getVisibility() == View.VISIBLE ? emptyHint : null;
        if (visible == null) {
            return;
        }
        int contentHeight = visible.getHeight();
        int rootHeight = root.getHeight();
        if (contentHeight <= 0 || rootHeight <= 0) {
            // Ainda não mediu. Os listeners de layout chamam de novo quando
            // houver altura; repetir por post aqui só gastaria frames.
            return;
        }

        int availableTop = root.getPaddingTop() + resultScroll.getTop();
        int availableBottom = rootHeight - root.getPaddingBottom();
        int margin = ThemeHelper.dp(this, 16);
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                availableTop, availableBottom, contentHeight, rootHeight / 2, margin);

        if (resultContent.getMinimumHeight() != placement.viewHeight) {
            resultContent.setMinimumHeight(placement.viewHeight);
        }
        if (visible == resultBlock) {
            resultBlock.setTranslationY(placement.translationY);
            emptyHint.setTranslationY(0f);
        } else {
            emptyHint.setTranslationY(placement.translationY);
            resultBlock.setTranslationY(0f);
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
