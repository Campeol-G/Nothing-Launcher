package com.minimal.launcher;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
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
 * perto do polegar da mão dominante. O desenho parte do espaço útil da janela,
 * não da tela física: em tela baixa ou com fonte grande, a lista rola em vez
 * de esconder o que ficou embaixo.
 */
public final class HomeActivity extends AppCompatActivity
        implements AppListCallback, AppMenu.Listener, SystemTimeWatcher.Listener {

    /** Piso da data, em sp: com fonte do sistema em 2,0×, vale 22dp na tela. */
    private static final int DATE_FLOOR_SP = 11;

    /** Piso do relógio, em dp. É reduzido se a faixa disponível for menor. */
    private static final int CLOCK_FLOOR_DP = 24;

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
    private int fitFavorites;
    private boolean favoritesScroll;
    private int maxFavorites;
    private int headerHeightPx;
    private RecentsGesture recentsGesture;
    private SearchGesture searchGesture;

    /** Assinatura do último cálculo: evita reaplicar o mesmo desenho. */
    private String metricsSignature = "";
    private float appliedScale;

    /** Cache da altura de uma linha, por largura e escala efetiva. */
    private int rowCacheWidth = -1;
    private float rowCacheScale = -1f;
    private int rowCacheHeight;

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

        // A tipografia vem antes das medidas: o piso do cabeçalho depende da
        // altura real da linha da data.
        applyTypography();
        applyHomeMetrics();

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
        favoritesList.setLayoutParams(params);
        favoritesList.setPadding(0, 0, 0, 0);

        // Na paisagem um canto deixa meia tela vazia: a lista é match_parent e cada linha se centraliza.
        if (getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE) {
            favoritesAdapter.setTextGravity(Gravity.CENTER);
        }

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

        // A raiz muda de tamanho e de padding com insets, multijanela e dobra.
        root.addOnLayoutChangeListener((v, left, top, right, bottom,
                                        oldLeft, oldTop, oldRight, oldBottom) ->
                applyHomeMetrics());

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
        // Insets e tamanho de janela podem ter mudado enquanto a tela estava parada.
        applyHomeMetrics();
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

        String extended = ClockFormatter.dateExtended(this, now);
        boolean numeric = Prefs.DATE_NUMERIC.equals(prefs.getDateFormat())
                || dateTooWide(extended);
        date.setText(numeric
                ? ClockFormatter.dateNumeric(this, now)
                : extended);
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
     * Calcula o desenho a partir da janela menos os insets e o padding da raiz.
     * A assinatura inclui largura, altura, os quatro paddings e a escala: só
     * reaplica quando um deles muda, o que evita loop de layout.
     */
    private void applyHomeMetrics() {
        int width = root.getWidth();
        int height = root.getHeight();
        if (width <= 0 || height <= 0) {
            // Antes do primeiro layout: estimativa para o primeiro frame.
            width = getResources().getDisplayMetrics().widthPixels;
            height = getResources().getDisplayMetrics().heightPixels;
        }

        float scale = LauncherUtils.getFontScale(this);
        // A quantidade entra na assinatura porque o estado de rolagem depende
        // dela: adicionar um favorito pode fazer a lista deixar de caber.
        String signature = width + "|" + height + '|'
                + root.getPaddingLeft() + '|' + root.getPaddingTop() + '|'
                + root.getPaddingRight() + '|' + root.getPaddingBottom() + '|'
                + scale + '|' + favoritesStore.getFavorites().size();
        if (signature.equals(metricsSignature)) {
            return;
        }
        metricsSignature = signature;

        int usefulWidth = Math.max(1,
                width - root.getPaddingLeft() - root.getPaddingRight());
        int usefulHeight = LauncherUtils.contentHeightPx(height,
                root.getPaddingTop(), root.getPaddingBottom());

        boolean rescale = Math.abs(scale - appliedScale) > 0.0001f;
        appliedScale = scale;
        if (rescale) {
            applyTypography();
        }

        int rowHeight = rowHeightPx(usefulWidth, scale);
        int gap = clockListGapPx();
        int clockFloor = ThemeHelper.dp(this, CLOCK_FLOOR_DP);
        boolean stacked = Prefs.CLOCK_STACKED.equals(prefs.getClockFormat());

        int minHeader = dateLinePx() + (stacked ? 2 * clockFloor : clockFloor);
        int maxHeader = usefulHeight - gap - rowHeight;
        headerHeightPx = LauncherUtils.headerHeightPx(usefulHeight, minHeader, maxHeader);

        ViewGroup.LayoutParams rawHeader = header.getLayoutParams();
        FrameLayout.LayoutParams headerParams =
                (rawHeader instanceof FrameLayout.LayoutParams)
                        ? (FrameLayout.LayoutParams) rawHeader
                        : new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, headerHeightPx);
        headerParams.height = headerHeightPx;
        header.setLayoutParams(headerParams);

        int listArea = Math.max(0, usefulHeight - headerHeightPx - gap);
        fitFavorites = rowHeight > 0
                ? listArea / rowHeight
                : LauncherUtils.FAVORITES_MIN;
        maxFavorites = LauncherUtils.favoritesToShow(fitFavorites,
                LauncherUtils.FAVORITES_MAX,
                LauncherUtils.FAVORITES_MIN,
                LauncherUtils.FAVORITES_MAX);
        favoritesScroll = LauncherUtils.favoritesListScrolls(fitFavorites,
                favoritesStore.getFavorites().size(),
                LauncherUtils.FAVORITES_MIN);

        ViewGroup.LayoutParams rawList = favoritesList.getLayoutParams();
        FrameLayout.LayoutParams listParams =
                (rawList instanceof FrameLayout.LayoutParams)
                        ? (FrameLayout.LayoutParams) rawList
                        : new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.height = favoritesScroll
                ? Math.max(1, listArea)
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        listParams.topMargin = headerHeightPx + gap;
        favoritesList.setLayoutParams(listParams);

        applyClockAutosize();

        if (favoritesAdapter != null) {
            if (rescale) {
                favoritesAdapter = new AppListAdapter(this, visibleFavorites(), this);
                favoritesList.setAdapter(favoritesAdapter);
                if (getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE) {
                    favoritesAdapter.setTextGravity(Gravity.CENTER);
                }
            } else {
                favoritesAdapter.setItems(visibleFavorites());
            }
        }

        updateClock();
    }

    /**
     * Altura real de uma linha, com a fonte e o padding do adapter. Medir em
     * vez de estimar é o que impede a lista de passar da área visível.
     */
    private int rowHeightPx(int widthPx, float scale) {
        if (widthPx == rowCacheWidth
                && Math.abs(scale - rowCacheScale) < 0.0001f
                && rowCacheHeight > 0) {
            return rowCacheHeight;
        }

        TextView row = (TextView) LayoutInflater.from(this)
                .inflate(R.layout.item_app_name, null, false);
        row.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.app_name_size) * scale);
        row.setTypeface(FontCombo.getInterfaceFont(this));
        row.setSingleLine(true);
        row.setElegantTextHeight(true);
        row.measure(
                View.MeasureSpec.makeMeasureSpec(Math.max(1, widthPx),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));

        rowCacheWidth = widthPx;
        rowCacheScale = scale;
        rowCacheHeight = row.getMeasuredHeight();
        return rowCacheHeight;
    }

    /** Altura da linha da data no tamanho máximo, não no tamanho do autoSize. */
    private int dateLinePx() {
        TextPaint paint = new TextPaint(date.getPaint());
        paint.setTextSize(maxDateSizePx());
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return (int) Math.ceil(metrics.descent - metrics.ascent);
    }

    private float maxDateSizePx() {
        return getResources().getDimension(R.dimen.date_size)
                * LauncherUtils.getFontScale(this);
    }

    private float minDateSizePx() {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, DATE_FLOOR_SP,
                getResources().getDisplayMetrics());
    }

    /**
     * Data por extenso não cabe na largura nem no piso? Usa a numérica neste
     * desenho; a preferência por extenso continua gravada.
     */
    private boolean dateTooWide(String text) {
        int available = date.getWidth()
                - date.getPaddingLeft() - date.getPaddingRight();
        if (available <= 0) {
            available = root.getWidth()
                    - root.getPaddingLeft() - root.getPaddingRight()
                    - date.getPaddingLeft() - date.getPaddingRight();
        }
        if (available <= 0) {
            return false;
        }

        TextPaint paint = new TextPaint(date.getPaint());
        paint.setTextSize(minDateSizePx());
        paint.setLetterSpacing(date.getLetterSpacing());
        return LauncherUtils.useNumericDate(false, paint.measureText(text), available);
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

        date.setMaxLines(1);
        date.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.date_size) * scale);
        date.setAutoSizeTextTypeUniformWithConfiguration(
                Math.round(minDateSizePx()),
                Math.round(maxDateSizePx()),
                1,
                TypedValue.COMPLEX_UNIT_PX);
        clock.setTypeface(condensed
                ? FontCombo.getClockFontCondensed(this)
                : FontCombo.getClockFont(this));
        clockMinutes.setTypeface(FontCombo.getClockFont(this));
        date.setTypeface(FontCombo.getInterfaceFont(this));
    }

    /**
     * Empilhado divide a faixa ao meio: dois dígitos esbarram menos na largura.
     * O piso de 24dp cede se a faixa disponível for menor, para o relógio nunca
     * receber uma faixa negativa.
     */
    private void applyClockAutosize() {
        int available = Math.max(1, headerHeightPx - dateLinePx());
        int band = Prefs.CLOCK_STACKED.equals(prefs.getClockFormat())
                ? Math.max(1, available / 2)
                : available;

        int floor = Math.min(ThemeHelper.dp(this, CLOCK_FLOOR_DP),
                Math.max(1, band - 2));
        int ceiling = Math.max(floor, band);

        clock.setAutoSizeTextTypeUniformWithConfiguration(
                floor, ceiling, 1, TypedValue.COMPLEX_UNIT_PX);
        clockMinutes.setAutoSizeTextTypeUniformWithConfiguration(
                floor, ceiling, 1, TypedValue.COMPLEX_UNIT_PX);
    }

    // -------------------------------------------------------- favoritos

    /**
     * Os favoritos que cabem na tela. O que exceder o limite não é apagado:
     * fica guardado e continua alcançável pela busca.
     */
    @NonNull
    private List<AppEntry> visibleFavorites() {
        List<AppEntry> all = favoritesStore.getFavorites();
        int count = LauncherUtils.favoritesToShow(fitFavorites, all.size(),
                LauncherUtils.FAVORITES_MIN, LauncherUtils.FAVORITES_MAX);
        return all.size() <= count ? all : all.subList(0, count);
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
        // A altura da lista muda quando o número de favoritos cruza o espaço
        // disponível; recalcular antes de trocar os itens evita lista cortada.
        applyHomeMetrics();
        favoritesAdapter.setItems(visibleFavorites());
    }

    @Override
    public void onMenuDismissed() {
    }
}
