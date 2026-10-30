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
import com.minimal.launcher.rotinas.AtritoDialog;
import com.minimal.launcher.rotinas.Estado;
import com.minimal.launcher.rotinas.Minutos;
import com.minimal.launcher.rotinas.Modo;
import com.minimal.launcher.rotinas.NivelDnd;
import com.minimal.launcher.rotinas.RotinasActivity;
import com.minimal.launcher.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's single screen: time and date at the top, chosen apps without
 * icons and close to the dominant hand's thumb. The layout starts from the
 * window's usable space, not the physical screen: on a short screen or with a
 * large font, the list scrolls instead of hiding whatever fell below.
 */
public final class HomeActivity extends AppCompatActivity
        implements AppListCallback, AppMenu.Listener, SystemTimeWatcher.Listener {

    /** Date floor, in sp: with the system font at 2.0x, it is worth 22dp on screen. */
    private static final int DATE_FLOOR_SP = 11;

    /** Clock floor, in dp. It is lowered when the available band is smaller. */
    private static final int CLOCK_FLOOR_DP = 24;

    private EdgeGestureLayout root;
    private LinearLayout header;
    private TextView clock;
    private TextView clockMinutes;
    private TextView date;
    /** The routine that is on, under the clock; gone when there is none. */
    private TextView modoLine;
    /** The first warning, when there is one; the routines screen lists them all. */
    private TextView avisoLine;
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

    /** Signature of the last calculation: avoids reapplying the same layout. */
    private String metricsSignature = "";
    private float appliedScale;

    /** Cached height of one row, by width and effective scale. */
    private int rowCacheWidth = -1;
    private float rowCacheScale = -1f;
    private int rowCacheHeight;

    /** Preferences in use. When they change, the screen is recreated. */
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
        modoLine = findViewById(R.id.modo_line);
        avisoLine = findViewById(R.id.home_aviso);
        favoritesList = findViewById(R.id.favorites_list);

        ThemeHelper.applyInsets(this, root, 26, 22, 12);
        ThemeHelper.paint(this, root, false);
        ThemeHelper.applySystemBars(this);

        // Typography comes before the measurements: the header floor depends on
        // the real height of the date line.
        applyTypography();
        applyHomeMetrics();

        favoritesAdapter = new AppListAdapter(this, visibleFavorites(), this);
        favoritesList.setLayoutManager(new LinearLayoutManager(this));
        favoritesList.setAdapter(favoritesAdapter);

        // Side of the dominant hand: where the thumb reaches and sees the time.
        int horizontal = listHorizontalGravity(prefs.getDominantHand());
        ViewGroup.LayoutParams raw = favoritesList.getLayoutParams();
        FrameLayout.LayoutParams params = (raw instanceof FrameLayout.LayoutParams)
                ? (FrameLayout.LayoutParams) raw
                : new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.TOP | horizontal;
        favoritesList.setLayoutParams(params);
        favoritesList.setPadding(0, 0, 0, 0);

        // In landscape a corner leaves half the screen empty: the list is match_parent and each row centers itself.
        if (getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE) {
            favoritesAdapter.setTextGravity(Gravity.CENTER);
        }

        // Long press on the empty area: does not depend on where the drag began.
        root.setOnLongClickListener(v -> {
            startActivity(new Intent(this, SearchActivity.class));
            return true;
        });

        header.setOnLongClickListener(v -> {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        });

        // The line of the routine is the door out of it: it opens the wait and the
        // phrase, which is the only way out a block has. Without a block it opens
        // the routines screen, which is where the switch lives.
        modoLine.setOnClickListener(v -> sairDoBloco());
        avisoLine.setOnClickListener(v ->
                startActivity(new Intent(this, RotinasActivity.class)));

        // The previews come after every findViewById: they inflate the same
        // screens and have repeated ids.
        ViewGroup previewHost = findViewById(R.id.preview_host);
        searchGesture = new SearchGesture(this, root, favoritesList, previewHost);
        searchGesture.bind();
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        // The root changes size and padding with insets, split screen and fold.
        root.addOnLayoutChangeListener((v, left, top, right, bottom,
                                        oldLeft, oldTop, oldRight, oldBottom) ->
                applyHomeMetrics());

        // On the home screen back does nothing: it is the app's last activity.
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

        // Recreating is cheaper than a screen-local "refresh", and the transition is off by style.
        String current = prefsSignature();
        if (!current.equals(appliedPrefs)) {
            appliedPrefs = current;
            recreate();
            return;
        }

        // The gesture may have left the root offset and the preview visible. The
        // transition never touches alpha, but alpha goes back to 1 as a safety
        // net: it was what left the Home invisible on the previous attempt.
        searchGesture.bind();
        searchGesture.reset();
        recentsGesture.bind();
        recentsGesture.reset();
        root.setAlpha(1f);

        // Device wallpaper, if the person asked it to follow the color: here, not
        // at process start — the color may have changed.
        WallpaperHelper.applyIfNeeded(this);

        ThemeHelper.applySystemBars(this);
        // Insets and window size may have changed while the screen was stopped.
        applyHomeMetrics();
        // Coming back from another app is when a block most likely started or
        // ended: the state is checked here, not only on the minute tick.
        Modo.atualizar(this);
        updateClock();
        // Favorites may have been added in search or removed from the menu.
        favoritesAdapter.setItems(visibleFavorites());
    }

    @Override
    protected void onStop() {
        timeWatcher.stop();
        super.onStop();
    }

    /**
     * Preferences that change the layout, with the effective scale — that is
     * what shows up in every setTextSize. Orientation is not part of it: the
     * manifest keeps this screen out of configChanges, and auto-sizing measures
     * the long edge.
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

    // --------------------------------------------------------------- clock

    @Override
    public void onSystemTimeChanged() {
        // The minute is the heartbeat of the schedule: the block that starts now
        // gets applied here, and the one that just ended gives the phone back.
        Modo.atualizar(this);
        updateClock();
    }

    /**
     * The line that says which routine is on: the block and when it ends, the
     * skipped mark, the other blocks sharing the instant, or the setup state
     * while routines are off.
     */
    private void updateModoLine(@NonNull Modo.Permissao permissao) {
        Estado estado = permissao.estado;
        String perfil = estado.perfilPrincipal;

        if (!permissao.status.ligadas) {
            // The fallback example is not a saved text: on a fresh install the
            // line stays hidden until there is something to turn back on.
            if (prefs.getRotinasAtiva().trim().isEmpty()) {
                mostrarModoLine(View.GONE);
                return;
            }
            modoLine.setText(R.string.modo_line_desligadas);
            mostrarModoLine(View.VISIBLE);
            return;
        }
        if (perfil == null) {
            if (!permissao.status.pausaLinha.isEmpty()) {
                modoLine.setText(getString(R.string.modo_line_pausa,
                        permissao.status.pausaLinha));
                mostrarModoLine(View.VISIBLE);
                return;
            }
            mostrarModoLine(View.GONE);
            return;
        }
        if (estado.pulado) {
            modoLine.setText(getString(R.string.modo_line_pulado, perfil));
        } else {
            int outros = Math.max(0, estado.ativas.size() - 1);
            if (estado.proxima == null) {
                modoLine.setText(outros == 0
                        ? perfil
                        : getString(R.string.modo_line_mais_sem_hora, perfil, outros));
            } else {
                String hora = Minutos.texto(estado.proxima.hora);
                modoLine.setText(outros == 0
                        ? getString(R.string.modo_line_ate, perfil, hora)
                        : getString(R.string.modo_line_mais, perfil, outros, hora));
            }
            if (!permissao.status.ajusteMarca.isEmpty()) {
                modoLine.append(" · " + getString(
                        "swapped".equals(permissao.status.ajusteMarca)
                                ? R.string.modo_line_swapped
                                : R.string.modo_line_adjusted));
            }
        }
        mostrarModoLine(View.VISIBLE);
    }

    /** The first warning only: the routines screen is where each one is explained. */
    private void updateAviso(@NonNull Modo.Permissao permissao) {
        Modo.Status status = permissao.status;
        String texto;
        if (status.rascunhoInvalido) {
            texto = getString(R.string.rotinas_aviso_rascunho);
        } else if (status.avisoDnd) {
            texto = getString(R.string.rotinas_aviso_dnd_reposto);
        } else if (status.enforcementParcial) {
            texto = getString(R.string.rotinas_aviso_parcial);
        } else if (status.suspensosPendentes > 0) {
            texto = getString(R.string.rotinas_aviso_suspensos, status.suspensosPendentes);
        } else if (!status.dndAcesso && permissao.estado.dnd != NivelDnd.NAO_MEXER) {
            texto = getString(R.string.rotinas_aviso_dnd);
        } else if (!status.alarmeExato) {
            texto = getString(R.string.rotinas_aviso_alarme);
        } else {
            texto = null;
        }
        if (texto == null) {
            mostrarAviso(View.GONE);
            return;
        }
        avisoLine.setText(texto);
        mostrarAviso(View.VISIBLE);
    }

    /** Showing or hiding the line changes the clock's band: it is recomputed here. */
    private void mostrarModoLine(int visibilidade) {
        if (modoLine.getVisibility() == visibilidade) {
            return;
        }
        modoLine.setVisibility(visibilidade);
        applyClockAutosize();
    }

    /** Same band account as the routine line: the warning also takes from the clock. */
    private void mostrarAviso(int visibilidade) {
        if (avisoLine.getVisibility() == visibilidade) {
            return;
        }
        avisoLine.setVisibility(visibilidade);
        applyClockAutosize();
    }

    /** Out of the block: the wait and the phrase; outside it, the routines screen. */
    private void sairDoBloco() {
        Modo.Permissao permissao = Modo.agora(this);
        String perfil = permissao.estado.perfilPrincipal;
        if (perfil == null || permissao.estado.pulado) {
            startActivity(new Intent(this, RotinasActivity.class));
            return;
        }
        // Opening the way out is what clears the warning: the person is standing
        // in the door.
        Modo.limparAviso(this);
        AtritoDialog.abrir(this,
                getString(R.string.saida_titulo, perfil),
                getString(R.string.saida_msg),
                getString(R.string.rotinas_frase_saida),
                getString(R.string.saida_confirmar),
                () -> {
                    Modo.pular(this);
                    recreate();
                });
    }

    private void updateClock() {
        Modo.Permissao permissao = Modo.agora(this);
        updateModoLine(permissao);
        updateAviso(permissao);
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
     * Where the list sits: on the dominant hand's side, or in the middle of the
     * screen.
     *
     * The middle is for people who use both hands: the list stops being a
     * corner and becomes the middle of the screen, which is where the eye
     * already is, on the clock.
     */
    private static int listHorizontalGravity(String dominantHand) {
        if (Prefs.ALIGN_CENTER.equals(dominantHand)) {
            return Gravity.CENTER_HORIZONTAL;
        }
        return Prefs.ALIGN_RIGHT.equals(dominantHand) ? Gravity.END : Gravity.START;
    }

    // --------------------------------------------------- time and date block

    /**
     * Computes the layout from the window minus the insets and the root
     * padding. The signature includes width, height, the four paddings and the
     * scale: it only reapplies when one of them changes, which avoids a layout
     * loop.
     */
    private void applyHomeMetrics() {
        int width = root.getWidth();
        int height = root.getHeight();
        if (width <= 0 || height <= 0) {
            // Before the first layout: an estimate for the first frame.
            width = getResources().getDisplayMetrics().widthPixels;
            height = getResources().getDisplayMetrics().heightPixels;
        }

        float scale = LauncherUtils.getFontScale(this);
        // The count is part of the signature because the scroll state depends
        // on it: adding a favorite can make the list stop fitting.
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
     * Real height of one row, with the adapter's font and padding. Measuring
     * instead of estimating is what keeps the list from overflowing the visible
     * area.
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

    /** Date line height at the maximum size, not at the autoSize size. */
    private int dateLinePx() {
        TextPaint paint = new TextPaint(date.getPaint());
        paint.setTextSize(maxDateSizePx());
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return (int) Math.ceil(metrics.descent - metrics.ascent);
    }

    /** Height of the routine line, measured from the font and not from the view:
     *  the value is needed before the first layout, when the view has no height. */
    private int modoLinePx() {
        return lineHeightPx(R.dimen.mode_line_size) + clockDateGapPx();
    }

    /**
     * The warning may wrap to two lines; the band reserves both before the first
     * layout, when the view has no line count yet. Under-reserving here would let
     * the warning push the clock out on the very frame it appears.
     */
    private int avisoLinePx() {
        return 2 * lineHeightPx(R.dimen.home_aviso_size) + clockDateGapPx();
    }

    private int lineHeightPx(int dimen) {
        TextPaint paint = new TextPaint(modoLine.getPaint());
        paint.setTextSize(getResources().getDimension(dimen)
                * LauncherUtils.getFontScale(this));
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return (int) Math.ceil(metrics.descent - metrics.ascent);
    }

    private int clockDateGapPx() {
        return getResources().getDimensionPixelSize(R.dimen.clock_date_gap);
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
     * Written-out date does not fit the width, even at the floor? This layout
     * uses the numeric one; the written-out preference stays saved.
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
     * Font for each field, according to the chosen format. Stacked puts the
     * hours in clock and the minutes in clock_minutes; single line hides the
     * minutes and gives the weight back to the top clock.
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
        modoLine.setTypeface(FontCombo.getInterfaceFont(this));
        modoLine.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.mode_line_size) * scale);
        avisoLine.setTypeface(FontCombo.getInterfaceFont(this));
        avisoLine.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.home_aviso_size) * scale);
    }

    /**
     * Stacked splits the band in half: two digits collide less with the width.
     * The 24dp floor gives way when the available band is smaller, so the clock
     * never receives a negative band.
     */
    private void applyClockAutosize() {
        // The routine line and the warning live inside the block and take their
        // band from the clock: a band of zero is what pushing it out looks like.
        int daRotina = modoLine.getVisibility() == View.VISIBLE ? modoLinePx() : 0;
        int doAviso = avisoLine.getVisibility() == View.VISIBLE ? avisoLinePx() : 0;
        int available = Math.max(1,
                headerHeightPx - dateLinePx() - daRotina - doAviso);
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

    // ----------------------------------------------------------- favorites

    /**
     * The favorites that fit on the screen. Whatever exceeds the limit is not
     * deleted: it stays stored and remains reachable through search.
     */
    @NonNull
    private List<AppEntry> visibleFavorites() {
        List<AppEntry> all = favoritesStore.getFavorites();
        // Hidden apps leave the screen too: a favorite that opens during the block
        // is the block not working.
        Modo.Permissao permissao = Modo.agora(this);
        List<AppEntry> visiveis = all;
        if (!permissao.semRestricao()) {
            visiveis = new ArrayList<>(all.size());
            for (AppEntry entry : all) {
                if (permissao.permitido(entry.packageName)) {
                    visiveis.add(entry);
                }
            }
        }
        int count = LauncherUtils.favoritesToShow(fitFavorites, visiveis.size(),
                LauncherUtils.FAVORITES_MIN, LauncherUtils.FAVORITES_MAX);
        return visiveis.size() <= count ? visiveis : visiveis.subList(0, count);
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
        // The list height changes when the number of favorites crosses the
        // available space; recalculating before swapping the items avoids a
        // clipped list.
        applyHomeMetrics();
        favoritesAdapter.setItems(visibleFavorites());
    }

    @Override
    public void onMenuDismissed() {
    }
}
