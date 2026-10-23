package com.minimal.launcher;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.WallpaperHelper;
import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppListAdapter;
import com.minimal.launcher.apps.AppListCallback;
import com.minimal.launcher.apps.AppMenu;
import com.minimal.launcher.apps.FavoritesStore;
import com.minimal.launcher.settings.SettingsActivity;

import java.util.List;

/**
 * Tela única do launcher: hora e data no topo, apps escolhidos sem ícone e
 * perto do polegar da mão dominante. A lista nunca rola — o excedente do
 * limite vai para a busca, e relógio e data ficam fora do RecyclerView.
 */
public final class HomeActivity extends AppCompatActivity
        implements AppListCallback, AppMenu.Listener, SystemTimeWatcher.Listener {

    private EdgeGestureLayout root;
    private LinearLayout header;
    private TextView clock;
    private TextView clockMinutes;
    private TextView date;
    private RecyclerView favoritesList;

    private Prefs prefs;
    private FavoritesStore favoritesStore;
    private AppListAdapter favoritesAdapter;
    private SystemTimeWatcher timeWatcher;
    private int maxFavorites;
    private int headerHeightPx;
    private RecentsGesture recentsGesture;
    private SearchGesture searchGesture;

    /** Preferências em uso. Quando mudam, a tela é recriada. */
    private String appliedPrefs = "";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        prefs = new Prefs(this);
        favoritesStore = new FavoritesStore(this);

        root = findViewById(R.id.root);
        header = findViewById(R.id.header);
        clock = findViewById(R.id.clock);
        clockMinutes = findViewById(R.id.clock_minutes);
        date = findViewById(R.id.date);
        favoritesList = findViewById(R.id.favorites_list);

        ThemeHelper.applyInsets(this, root, 26, 22, 12);
        ThemeHelper.paint(this, root, false);
        ThemeHelper.applySystemBars(this);

        applyHeaderHeight();
        applyTypography();
        applyClockAutosize();

        favoritesAdapter = new AppListAdapter(this, visibleFavorites(), this);
        favoritesList.setLayoutManager(new LinearLayoutManager(this));
        favoritesList.setAdapter(favoritesAdapter);

        // Lateral da mão dominante: onde o polegar alcança e vê o horário.
        int horizontal = horizontalDaLista(prefs.getDominantHand());
        ViewGroup.LayoutParams raw = favoritesList.getLayoutParams();
        FrameLayout.LayoutParams params = (raw instanceof FrameLayout.LayoutParams)
                ? (FrameLayout.LayoutParams) raw
                : new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.TOP | horizontal;
        params.topMargin = headerHeightPx + clockListGapPx();
        favoritesList.setLayoutParams(params);
        favoritesList.setPadding(0, 0, 0, 0);

        // Na paisagem um canto deixa meia tela vazia: a lista é match_parent e cada linha se centraliza.
        if (getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE) {
            favoritesAdapter.setTextGravity(Gravity.CENTER);
        }

        maxFavorites = LauncherUtils.getMaxFavorites(this);

        // Toque longo na área vazia: não depende do começo do arrasto.
        root.setOnLongClickListener(v -> {
            startActivity(new Intent(this, SearchActivity.class));
            return true;
        });

        header.setOnLongClickListener(v -> {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        });

        // Os previews vêm depois de todos os findViewById: eles inflam as
        // mesmas telas e têm ids repetidos.
        ViewGroup previewHost = findViewById(R.id.preview_host);
        searchGesture = new SearchGesture(this, root, favoritesList, previewHost);
        searchGesture.bind();
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        // Na tela inicial o voltar não faz nada: é a última activity do app.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
            }
        });

        appliedPrefs = prefsSignature();
        updateClock();
    }

    @Override
    protected void onStart() {
        super.onStart();
        timeWatcher = new SystemTimeWatcher(this, this);
        timeWatcher.start();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Recriar é mais barato que um "atualize-se" em tela só, e a transição está desligada por estilo.
        String current = prefsSignature();
        if (!current.equals(appliedPrefs)) {
            appliedPrefs = current;
            recreate();
            return;
        }

        // O gesto pode ter deixado a raiz deslocada e o preview visível. A
        // transição nunca mexe em alpha, mas o alpha volta a 1 por segurança:
        // era ele que deixava a Home invisível na tentativa anterior.
        searchGesture.bind();
        searchGesture.reset();
        recentsGesture.bind();
        recentsGesture.reset();
        root.setAlpha(1f);

        // Wallpaper do aparelho, se a pessoa mandou seguir a cor: aqui, e não no início do processo — a cor pode ter mudado.
        WallpaperHelper.aplicarSePrecisar(this);

        ThemeHelper.applySystemBars(this);
        updateClock();
        // Favoritos podem ter sido adicionados na busca ou removidos no menu.
        favoritesAdapter.setItems(visibleFavorites());
    }

    @Override
    protected void onStop() {
        timeWatcher.stop();
        super.onStop();
    }

    /**
     * Preferências que mudam o desenho, com a escala efetiva — é ela que
     * aparece em cada setTextSize. A orientação não entra: o manifesto tira
     * esta tela do configChanges, e o ajuste automático mede a borda mais longa.
     */
    private String prefsSignature() {
        return prefs.getDominantHand() + '|'
                + LauncherUtils.getFontScale(this) + '|'
                + LauncherUtils.getFontFactor(this) + '|'
                + prefs.getColorCombo() + '|'
                + prefs.getFontCombo() + '|'
                + prefs.getClockFormat() + '|'
                + prefs.getDateFormat() + '|'
                + prefs.getGestureRecents().key() + '|'
                + prefs.getGestureSearch().key();
    }

    // ------------------------------------------------------------- relógio

    @Override
    public void onSystemTimeChanged() {
        updateClock();
    }

    private void updateClock() {
        long now = System.currentTimeMillis();
        boolean stacked = Prefs.CLOCK_STACKED.equals(prefs.getClockFormat());
        if (stacked) {
            clock.setText(ClockFormatter.hours(this, now));
            clockMinutes.setText(ClockFormatter.minutes(this, now));
        } else {
            clock.setText(ClockFormatter.time(this, now));
        }
        date.setText(Prefs.DATE_NUMERIC.equals(prefs.getDateFormat())
                ? ClockFormatter.dateNumeric(this, now)
                : ClockFormatter.dateExtended(this, now));
    }

    private int clockListGapPx() {
        return getResources().getDimensionPixelSize(R.dimen.clock_list_gap);
    }

    /**
     * Onde a lista fica: na lateral da mão dominante, ou no meio da tela.
     *
     * O meio é para quem usa as duas mãos: a lista deixa de ser um canto e
     * vira o meio da tela, que é onde o olho já está, no relógio.
     */
    private static int horizontalDaLista(String dominantHand) {
        if (Prefs.ALIGN_CENTER.equals(dominantHand)) {
            return Gravity.CENTER_HORIZONTAL;
        }
        return Prefs.ALIGN_RIGHT.equals(dominantHand) ? Gravity.END : Gravity.START;
    }

    // ------------------------------------------------- bloco de hora e data

    /**
     * Altura fixa em px, nunca wrap_content: o autoSize do relógio só funciona
     * com a altura conhecida. São FrameLayout.LayoutParams porque quem decide a
     * classe é o pai; LinearLayout.LayoutParams estoura com ClassCastException.
     */
    private void applyHeaderHeight() {
        headerHeightPx = LauncherUtils.getHeaderHeightPx(this);
        ViewGroup.LayoutParams raw = header.getLayoutParams();
        FrameLayout.LayoutParams params = (raw instanceof FrameLayout.LayoutParams)
                ? (FrameLayout.LayoutParams) raw
                : new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, headerHeightPx);
        params.height = headerHeightPx;
        header.setLayoutParams(params);
    }

    /**
     * Fonte de cada campo, conforme o formato escolhido. Empilhado põe as
     * horas em clock e os minutos em clock_minutes; linha única esconde os
     * minutos e devolve o peso ao relógio de cima.
     */
    private void applyTypography() {
        float scale = LauncherUtils.getFontScale(this);
        boolean stacked = Prefs.CLOCK_STACKED.equals(prefs.getClockFormat());
        boolean condensed = !stacked;

        clockMinutes.setVisibility(stacked ? View.VISIBLE : View.GONE);

        date.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.date_size) * scale);
        clock.setTypeface(condensed
                ? FontCombo.getClockFontCondensed(this)
                : FontCombo.getClockFont(this));
        clockMinutes.setTypeface(FontCombo.getClockFont(this));
        date.setTypeface(FontCombo.getInterfaceFont(this));
    }

    /**
     * Empilhado divide a faixa ao meio: dois dígitos esbarram menos na largura.
     * Teto é a altura abaixo da data; piso é pequeno de propósito.
     */
    private void applyClockAutosize() {
        float dateHeight = getResources().getDimension(R.dimen.date_size)
                * LauncherUtils.getFontScale(this);
        int available = Math.max(1, headerHeightPx - Math.round(dateHeight));
        int floor = ThemeHelper.dp(this, 24);

        // Empilhado: metade para cada linha. Linha única: a faixa inteira.
        boolean stacked = Prefs.CLOCK_STACKED.equals(prefs.getClockFormat());
        int ceiling = stacked ? available / 2 : available;
        ceiling = Math.max(floor + 2, ceiling);

        clock.setAutoSizeTextTypeUniformWithConfiguration(
                floor, ceiling, 2, TypedValue.COMPLEX_UNIT_PX);
        clockMinutes.setAutoSizeTextTypeUniformWithConfiguration(
                floor, ceiling, 2, TypedValue.COMPLEX_UNIT_PX);
    }

    // -------------------------------------------------------- favoritos

    /**
     * Os favoritos que cabem na tela. O que exceder o limite não é apagado:
     * fica guardado e continua alcançável pela busca.
     */
    @NonNull
    private List<AppEntry> visibleFavorites() {
        List<AppEntry> all = favoritesStore.getFavorites();
        return all.size() <= maxFavorites
                ? all
                : all.subList(0, maxFavorites);
    }

    @Override
    public void onAppClick(@NonNull AppEntry entry) {
        entry.launch(this);
    }

    @Override
    public boolean onAppLongClick(@NonNull View itemView, @NonNull AppEntry entry) {
        AppMenu.show(this, entry, this, maxFavorites);
        return true;
    }

    @Override
    public void onFavoritesChanged() {
        favoritesAdapter.setItems(visibleFavorites());
    }

    @Override
    public void onMenuDismissed() {
    }
}
