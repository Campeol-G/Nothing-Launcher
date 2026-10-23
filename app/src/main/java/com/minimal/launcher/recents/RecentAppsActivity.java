package com.minimal.launcher.recents;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.provider.Settings;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.LauncherUtils;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.R;
import com.minimal.launcher.SlideAnimation;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;

import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Apps usados recentemente, em só texto.
 *
 * Sem ícone nem miniatura, como a tela inicial. O X é a única diferença:
 * encerrar o app é o que ele tenta por baixo, e pode não acontecer. App fora
 * da lista do launcher e sem permissão de dados de uso: a tela diz como
 * conseguir.
 */
public final class RecentAppsActivity extends AppCompatActivity
        implements RecentListAdapter.Callback, RecentAppsSource.Callback,
        EdgeGestureLayout.SideGestureBlocker {

    /** O app do Shizuku, para o aviso levar direto à tela dele. */
    private static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";

    /**
     * Um terço da linha, e não a metade padrão do ItemTouchHelper:
     * atravessar metade para confirmar algo já decidido é pedir precisão de
     * comando. Não é tão baixo que o arrasto de rolagem apague.
     */
    private static final float LIMIAR_APAGAR = 0.35f;

    /**
     * De que lado a tela entra quando ela foi aberta por arrasto: o lado pelo
     * qual ela entra, e não a direção do dedo — quem converte é quem monta o
     * intent.
     */
    private static final String EXTRA_LADO = "minimal.launcher/LADO";
    private static final int LADO_NENHUM = 0;
    private static final int LADO_DA_ESQUERDA = 1;
    private static final int LADO_DA_DIREITA = 2;

    /** O preview da tela de origem já fez a entrada; não repetir a animação. */
    private static final String EXTRA_JA_ANIMADO = "minimal.launcher/RECENTS_JA_ANIMADO";

    /**
     * @param dragDirecao EdgeGestureLayout.DIRECTION_RIGHT para o dedo ter ido
     *                    para a direita; a tela entra pela esquerda.
     */
    @NonNull
    public static Intent intentEnteringFrom(@NonNull Context context, int dragDirecao) {
        return new Intent(context, RecentAppsActivity.class)
                .putExtra(EXTRA_LADO, dragDirecao == EdgeGestureLayout.DIRECTION_RIGHT
                        ? LADO_DA_ESQUERDA : LADO_DA_DIREITA);
    }

    /** O preview já mostrou a tela; a activity real entra sem animação própria. */
    @NonNull
    public static Intent intentAfterPreview(@NonNull Context context, int dragDirecao) {
        return intentEnteringFrom(context, dragDirecao).putExtra(EXTRA_JA_ANIMADO, true);
    }

    /**
     * O DismissedStore e o ShizukuTaskKiller nascem no onCreate, e não em
     * inicializador de campo: um inicializador roda antes de o Context ser
     * anexado, e o getApplicationContext() do store devolveria null.
     */
    private ShizukuTaskKiller killer;
    private Prefs prefs;
    private DismissedStore dismissedStore;

    private EdgeGestureLayout root;
    private RecyclerView list;
    private View hintScroll;
    private TextView hint;
    private TextView clearAll;
    private RecentListAdapter adapter;

    /**
     * Qual leitura a tela está mostrando: cada onResume enfileira uma leitura,
     * e sem este número uma leitura antiga pode chegar depois do X e repor a
     * linha que o usuário acabou de tirar.
     */
    private int loadToken;

    /**
     * De que lado a tela entrou, para o voltar sair pelo mesmo lado. Guardado
     * mesmo sem animação: atalho do sistema também precisa saber o lado.
     */
    private int ladoDeEntrada = LADO_NENHUM;

    /** A primeira volta pode estar no meio da animação de entrada. */
    private boolean primeiraEntrada = true;

    /**
     * Os apps que a tela mostra, para o "limpar tudo" saber o que encerrar. Não
     * é a lista do adapter: é sem o botão do fim.
     */
    private final List<AppEntry> shown = new ArrayList<>();

    /**
     * De onde a lista está na tela, para converter o toque em coordenada dela.
     * Reaproveitado porque a lista não anda entre um DOWN e o arrasto que ele
     * começa.
     */
    private final int[] origemDaLista = new int[2];

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recent_apps);

        EdgeGestureLayout raiz = findViewById(R.id.root);
        root = raiz;
        list = findViewById(R.id.recent_apps_list);
        hintScroll = findViewById(R.id.recent_hint_scroll);
        hint = findViewById(R.id.recent_hint);
        clearAll = findViewById(R.id.recent_clear_all);
        prefs = new Prefs(this);
        dismissedStore = new DismissedStore(this);
        killer = new ShizukuTaskKiller(getPackageName());

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        // Deslizar para baixo fecha, como na busca. A lista rola primeiro: sem
        // isso um arrasto para ver os apps antigos fecharia a tela.
        bindDownGesture(list);

        // Arrasto horizontal fecha, para os dois lados: o inverso exato do
        // gesto que abriu a tela. Fechar não depende da preferência de abrir.
        root.setSideGesture(true, true, new EdgeGestureLayout.OnGestureListener() {
            @Override
            public void onGestureComplete(int direction) {
                sairParaO(direction);
            }
        });

        // ...mas só onde não há app. Decidido no DOWN, e não a cada MOVE: o
        // dono do gesto é de onde o dedo partiu.
        root.setSideGestureBlocker(this);

        // O voltar do Android fecha a tela pelo mesmo lado em que ela entrou.
        // Sem isto é um corte seco no meio de um launcher que desliza.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Entrou pela esquerda, sai pela direita: a dobra é a mesma
                // das duas pontas. Sem lado, sai pela direita.
                sairParaO(ladoDeEntrada == LADO_DA_DIREITA
                        ? EdgeGestureLayout.DIRECTION_LEFT
                        : EdgeGestureLayout.DIRECTION_RIGHT);
            }
        });

        // Se veio por arrasto, a tela entra deslizando pelo lado oposto ao
        // dedo. Quando veio do preview, ele já fez essa entrada.
        ladoDeEntrada = getIntent().getIntExtra(EXTRA_LADO, LADO_NENHUM);
        boolean jaAnimado = getIntent().getBooleanExtra(EXTRA_JA_ANIMADO, false);
        if (savedInstanceState == null && !jaAnimado) {
            animarEntrada(getIntent());
        }

        LinearLayoutManager linhas = new LinearLayoutManager(this);
        // A lista se levanta do botão, e não do topo: sem isto o primeiro app
        // nasce colado no status bar.
        linhas.setStackFromEnd(true);
        list.setLayoutManager(linhas);
        list.setAdapter(adapter = new RecentListAdapter(this, new ArrayList<>(), this));

        // O arrasto que apaga a linha vive no RecyclerView: sem a recusa os
        // dois escutam o mesmo arrasto e a tela fecha junto com a linha.
        ligarArrastoParaApagar();

        // O pé e a dica usam o mesmo estilo das linhas de apps: fonte e cor em
        // runtime, como o adapter faz.
        int foreground = ThemeHelper.getHomeForegroundColor(this);
        float scale = LauncherUtils.getFontScale(this);
        for (TextView footer : new TextView[]{clearAll, hint}) {
            footer.setTypeface(FontCombo.getInterfaceFont(this));
            footer.setTextColor(foreground);
        }
        clearAll.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.recent_clear_all_size) * scale);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.recent_hint_size) * scale);

        // O "Limpar tudo" é uma view fixa, e não uma linha: mesma área de toque
        // sempre.
        clearAll.setOnClickListener(v -> onClearAll());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (primeiraEntrada) {
            // A primeira volta pode estar no meio da animação de entrada; o
            // preview já deixou a tela no lugar quando veio do gesto.
            primeiraEntrada = false;
        } else {
            root.setTranslationX(0f);
            root.setTranslationY(0f);
            root.setAlpha(1f);
        }
        // Reler a cada volta: a lista é do sistema, e o uso dos últimos minutos
        // é justamente o que muda enquanto a tela está fechada.
        final int token = ++loadToken;
        // O consentimento entra assim que a tela abre, não no primeiro X.
        killer.requestPermission();
        RecentAppsSource.loadAsync(this, (entries, shizukuMissing) -> {
            // Uma leitura que já não é a atual não repõe nada: senão ela traz
            // de volta a linha que o X acabou de tirar.
            if (token != loadToken || isFinishing() || isDestroyed()) {
                return;
            }
            onLoaded(entries, shizukuMissing);
        });
    }

    // -------------------------------------------------------------- lista

    @Override
    public void onLoaded(@NonNull List<AppEntry> entries, boolean shizukuMissing) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (shizukuMissing) {
            // Sem Shizuku não há lista de tasks, e a lista velha não vale
            // nada: escondê-la, senão a pessoa lê "nada aberto" e o aviso ao
            // mesmo tempo.
            shown.clear();
            adapter.setItems(new ArrayList<>());
            list.setVisibility(View.GONE);
            clearAll.setVisibility(View.GONE);
            showHint(R.string.recent_shizuku_required, this::openShizuku);
            return;
        }
        shown.clear();
        shown.addAll(entries);
        publish();
    }

    private void publish() {
        // A lista não tem a linha do "Limpar tudo": ele é uma view fixa no pé.
        adapter.setItems(shown);
        list.setVisibility(View.VISIBLE);
        atualizarPe();
    }

    /**
     * O pé da tela, que é uma função da lista e nada mais. Sem nenhum app o
     * "Limpar tudo" some — limpar uma lista vazia não é ação, é um botão que
     * mente. Fora de publish() porque o onDismiss republicar ali cancelaria a
     * animação de saída.
     */
    private void atualizarPe() {
        if (shown.isEmpty()) {
            // Lista vazia é estado real, e não é acionável.
            clearAll.setVisibility(View.GONE);
            showHint(R.string.recent_empty, null);
        } else {
            clearAll.setVisibility(View.VISIBLE);
            hideHint();
        }
    }

    /**
     * @param action há algo a fazer? Então a linha abre algo. Uma linha só
     *               informativa não pode abrir a tela errada.
     */
    private void showHint(int text, @Nullable Runnable action) {
        boolean link = action != null;
        hint.setText(text);
        // O listener vem antes do setClickable: setOnClickListener(null) liga o
        // flag CLICKABLE de novo, e a frase voltaria a ser clicável.
        hint.setOnClickListener(link ? v -> action.run() : null);
        hint.setClickable(link);
        hint.setFocusable(link);
        // O fundo de toque só no que é link: informação que acende quando se
        // toca nela é botão com nome de frase.
        hint.setBackground(link ? ripple() : null);
        // Esmaecida só quando é informação; com ação, é a única instrução da
        // tela.
        hint.setAlpha(link ? 1f : 0.7f);
        hintScroll.setVisibility(View.VISIBLE);
        hint.setVisibility(View.VISIBLE);
        // Sem apps, a dica é o que pode rolar. Com apps, quem manda no gesto
        // continua sendo a lista.
        bindDownGesture(shown.isEmpty() ? hintScroll : list);
    }

    /** selectableItemBackground é resolvido pelo tema; não existe como recurso. */
    @Nullable
    private android.graphics.drawable.Drawable ripple() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId != 0
                ? androidx.core.content.ContextCompat.getDrawable(this, value.resourceId)
                : null;
    }

    private void hideHint() {
        hint.setVisibility(View.GONE);
        hintScroll.setVisibility(View.GONE);
        hint.setOnClickListener(null);
        hint.setBackground(null);
        list.setVisibility(View.VISIBLE);
        bindDownGesture(list);
    }

    /**
     * Abrir o Shizuku é a única forma de a tela ter lista: não há como ler as
     * tasks de um app de terceiro sem ele. Apontar para o Shizuku é um toque
     * na linha de texto, e não um botão.
     */
    private void openShizuku() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:" + SHIZUKU_PACKAGE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException noSuchScreen) {
            // ROM sem essa tela de configurações: a linha de texto já diz o que
            // fazer.
        }
    }

    // -------------------------------------------------------------- toques

    @Override
    public void onAppClick(@NonNull AppEntry entry) {
        entry.launch(this);
    }

    @Override
    public void onDismiss(@NonNull AppEntry entry, int position) {
        // A dispensa vai primeiro: é o que tira o app da lista e sobrevive à
        // falta de Shizuku. O instante é o do relógio monotônico: um app
        // reaberto tem task mais nova e volta sozinho.
        dismissedStore.dismiss(entry.packageName, android.os.SystemClock.elapsedRealtime());
        shown.remove(entry);
        RecentAppsSource.removeFromCache(entry.packageName);
        adapter.removeAt(position);
        atualizarPe();
        killOffMainThread(() -> killer.kill(entry.packageName));
    }

    // -------------------------------------------------------------- gesto

    /**
     * Arrasto que apaga a linha, para os dois lados. É o mesmo caminho do X, e
     * os dois de propósito: o X é o alvo que o dedo acha sem olhar. Só
     * dispensa, não arrasta: a ordem das linhas é a do sistema.
     */
    private void ligarArrastoParaApagar() {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direcao) {
                // A posição vem do holder, não do gesto: entre o arrasto e este
                // callback a lista pode ter rolado.
                int posicao = viewHolder.getBindingAdapterPosition();
                if (posicao == RecyclerView.NO_POSITION || posicao >= shown.size()) {
                    return;
                }
                onDismiss(shown.get(posicao), posicao);
            }

            @Override
            public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
                return LIMIAR_APAGAR;
            }
        }).attachToRecyclerView(list);
    }

    /**
     * O arrasto lateral é desta tela, ou de um app? Responde ao DOWN, quando
     * ainda se sabe de onde o dedo partiu. findChildViewUnder devolve null no
     * que não é linha: o vazio de cima, porque a lista cresce de baixo para
     * cima, e o respiro do padding.
     */
    @Override
    public boolean temAppEm(float rawX, float rawY) {
        list.getLocationOnScreen(origemDaLista);
        return list.findChildViewUnder(rawX - origemDaLista[0], rawY - origemDaLista[1]) != null;
    }

    /**
     * A tela entra pelo lado oposto ao do dedo: arrastou para a direita, vem
     * da esquerda, e a animação só confirma o lado para onde o olho já sabe.
     * Sem arrasto na origem, sem animação — deslizar sozinha é enfeite.
     */
    private void animarEntrada(@NonNull Intent deOnde) {
        ladoDeEntrada = deOnde.getIntExtra(EXTRA_LADO, LADO_NENHUM);
        if (ladoDeEntrada == LADO_NENHUM) {
            return;
        }
        SlideAnimation.entrarDoLado(root,
                ladoDeEntrada == LADO_DA_ESQUERDA
                        ? SlideAnimation.LADO_ESQUERDO : SlideAnimation.LADO_DIREITO);
    }

    /** A tela sai na direção do dedo, pelo mesmo caminho do de abrir, ao contrário. */
    private void sairParaO(int direcao) {
        SlideAnimation.sairParaOLado(root, direcao, this::finish);
    }

    /** O filho de rolagem muda com o que está na tela: lista ou dica. */
    private void bindDownGesture(@NonNull View scrollChild) {
        root.setEdgeGesture(EdgeGestureLayout.DIRECTION_DOWN, scrollChild,
                EdgeGestureLayout.OnGestureListener.simple(this::sairParaBaixo));
    }

    /** Desce para fechar, com a mesma animação que a busca usa. */
    private void sairParaBaixo() {
        SlideAnimation.sairParaBaixo(root, this::finish);
    }

    /** O pé da tela chama isto. Não vem do adapter: o botão saiu da lista. */
    public void onClearAll() {
        List<String> packages = new ArrayList<>(shown.size());
        for (AppEntry entry : shown) {
            packages.add(entry.packageName);
        }
        dismissedStore.clear();
        shown.clear();
        RecentAppsSource.clearCache();
        publish();
        killOffMainThread(() -> killer.killAll(packages));
    }

    /**
     * Encerrar fora da main thread: `newProcess` do Shizuku é transação de
     * binder bloqueante, e o "limpar tudo" faria uma por app. Quem chama tira
     * a linha antes, porque encerrar é o bônus e a resposta visível não espera.
     */
    private void killOffMainThread(@NonNull Runnable kill) {
        AppRepository.get(this).executeAsync(kill, () -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!killer.isAvailable()) {
                // Saíram da lista mas seguem rodando: é o que o X promete.
                showHint(R.string.recent_shizuku_missing, null);
            }
        });
    }
}