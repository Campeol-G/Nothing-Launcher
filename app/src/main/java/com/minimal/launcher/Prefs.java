package com.minimal.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** Preferências em um lugar só. Nada mais toca em SharedPreferences. */
public final class Prefs {

    public static final String NAME = "minimal_launcher";

    // Valores válidos.
    public static final String ALIGN_RIGHT = "right";   // dominante: direita
    public static final String ALIGN_LEFT = "left";     // dominante: esquerda
    public static final String ALIGN_CENTER = "center"; // lista no meio da tela

    public static final String VPOS_CENTER = "center";
    public static final String VPOS_BOTTOM = "bottom";

    /** Relógio em duas linhas (18 sobre 02) ou numa linha só, condensado. */
    public static final String CLOCK_STACKED = "stacked";
    public static final String CLOCK_LINE = "line";

    /** Data como número (06/10/2026) ou por extenso (6 de outubro de 2026). */
    public static final String DATE_NUMERIC = "numeric";
    public static final String DATE_EXTENDED = "extended";

    // Chaves.
    private static final String KEY_ALIGNMENT = "dominant_hand";
    private static final String KEY_VERTICAL_POSITION = "vertical_position";
    private static final String KEY_FONT_SCALE = "font_scale";
    private static final String KEY_COLOR_COMBO = "color_combo";
    private static final String KEY_FONT_COMBO = "font_combo";
    private static final String KEY_CLOCK_FORMAT = "clock_format";
    private static final String KEY_DATE_FORMAT = "date_format";
    private static final String KEY_WALLPAPER_SOLIDARIO = "wallpaper_solidario";
    private static final String KEY_WALLPAPER_APLICADA = "wallpaper_aplicada";
    private static final String KEY_GESTURE_RECENTS = "gesture_recents";
    private static final String KEY_GESTURE_SEARCH = "gesture_search";

    /** Escalas de fonte oferecidas nas configurações, do menor ao maior. */
    public static final float[] FONT_SCALES = {1.0f, 1.2f, 1.45f, 1.75f, 2.1f};

    private final SharedPreferences prefs;

    public Prefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    // -------------------------------------------------- dominante da mão (esq/dir)

    public String getDominantHand() {
        return prefs.getString(KEY_ALIGNMENT, ALIGN_RIGHT);
    }

    public void setDominantHand(String value) {
        prefs.edit().putString(KEY_ALIGNMENT, value).apply();
    }

    // ------------------------------------------------------ wallpaper

    /** O wallpaper do aparelho deve acompanhar a cor do app? */
    public boolean isWallpaperSolidario() {
        return prefs.getBoolean(KEY_WALLPAPER_SOLIDARIO, false);
    }

    /** Commit, e não apply: a escrita acontece logo antes do repaint do wallpaper,
     *  e o apply perderia a gravação junto com o processo. */
    public void setWallpaperSolidario(boolean value) {
        prefs.edit().putBoolean(KEY_WALLPAPER_SOLIDARIO, value).commit();
    }

    /** A cor que este app deixou no wallpaper por último. Zero = nunca pintou. */
    public int getWallpaperAplicada() {
        return prefs.getInt(KEY_WALLPAPER_APLICADA, 0);
    }

    public void setWallpaperAplicada(int color) {
        prefs.edit().putInt(KEY_WALLPAPER_APLICADA, color).commit();
    }

    // -------------------------------------------------- posição vertical

    public String getVerticalPosition() {
        return prefs.getString(KEY_VERTICAL_POSITION, VPOS_CENTER);
    }

    public void setVerticalPosition(String value) {
        prefs.edit().putString(KEY_VERTICAL_POSITION, value).apply();
    }

    // -------------------------------------------------- escala da fonte

    public float getFontScale() {
        return prefs.getFloat(KEY_FONT_SCALE, 1.0f);
    }

    public void setFontScale(float value) {
        prefs.edit().putFloat(KEY_FONT_SCALE, value).apply();
    }

    // -------------------------------------------------- cor e fontes (teste)

    public int getColorCombo() {
        return prefs.getInt(KEY_COLOR_COMBO, ColorCombo.CURRENT_COLOR_COMBO_INDEX);
    }

    public void setColorCombo(int value) {
        prefs.edit().putInt(KEY_COLOR_COMBO, value).apply();
    }

    public int getFontCombo() {
        return prefs.getInt(KEY_FONT_COMBO, FontCombo.CURRENT_FONT_COMBO_INDEX);
    }

    public void setFontCombo(int value) {
        prefs.edit().putInt(KEY_FONT_COMBO, value).apply();
    }

    // -------------------------------------------------- formato do relógio

    public String getClockFormat() {
        return prefs.getString(KEY_CLOCK_FORMAT, CLOCK_STACKED);
    }

    public void setClockFormat(String value) {
        prefs.edit().putString(KEY_CLOCK_FORMAT, value).apply();
    }

    // -------------------------------------------------- formato da data

    public String getDateFormat() {
        return prefs.getString(KEY_DATE_FORMAT, DATE_EXTENDED);
    }

    public void setDateFormat(String value) {
        prefs.edit().putString(KEY_DATE_FORMAT, value).apply();
    }

    // -------------------------------------------------- gestos

    /** Direção do gesto lateral que abre os recentes. */
    @NonNull
    public GestureSettings.Horizontal getGestureRecents() {
        return GestureSettings.Horizontal.fromKey(prefs.getString(
                KEY_GESTURE_RECENTS, GestureSettings.Horizontal.BOTH.key()));
    }

    public void setGestureRecents(@NonNull GestureSettings.Horizontal value) {
        prefs.edit().putString(KEY_GESTURE_RECENTS, value.key()).apply();
    }

    /** Direção do gesto vertical que abre a busca na Home. */
    @NonNull
    public GestureSettings.Vertical getGestureSearch() {
        return GestureSettings.Vertical.fromKey(prefs.getString(
                KEY_GESTURE_SEARCH, GestureSettings.Vertical.UP.key()));
    }

    public void setGestureSearch(@NonNull GestureSettings.Vertical value) {
        prefs.edit().putString(KEY_GESTURE_SEARCH, value.key()).apply();
    }
}
