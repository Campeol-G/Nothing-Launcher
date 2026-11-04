package com.minimal.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** Preferences in a single place. Nothing else touches SharedPreferences. */
public final class Prefs {

    public static final String NAME = "minimal_launcher";

    // Valid values.
    public static final String ALIGN_RIGHT = "right";    // dominant hand: right
    public static final String ALIGN_LEFT = "left";      // dominant hand: left
    public static final String ALIGN_CENTER = "center";  // list in the middle of the screen

    public static final String VPOS_CENTER = "center";
    public static final String VPOS_BOTTOM = "bottom";

    /** Clock on two lines (18 over 02) or on a single, condensed line. */
    public static final String CLOCK_STACKED = "stacked";
    public static final String CLOCK_LINE = "line";

    /** Date as a number (10/06/2026) or written out (October 6, 2026). */
    public static final String DATE_NUMERIC = "numeric";
    public static final String DATE_EXTENDED = "extended";

    // Keys.
    private static final String KEY_ALIGNMENT = "dominant_hand";
    private static final String KEY_VERTICAL_POSITION = "vertical_position";
    private static final String KEY_FONT_SCALE = "font_scale";
    private static final String KEY_COLOR_COMBO = "color_combo";
    private static final String KEY_FONT_COMBO = "font_combo";
    private static final String KEY_CLOCK_FORMAT = "clock_format";
    private static final String KEY_DATE_FORMAT = "date_format";
    // WHY: the stored names predate this rename; changing them would reset the
    // settings of everyone already running the app.
    private static final String KEY_WALLPAPER_FOLLOWS_COLOR = "wallpaper_solidario";
    private static final String KEY_APPLIED_WALLPAPER_COLOR = "wallpaper_aplicada";
    private static final String KEY_GESTURE_RECENTS = "gesture_recents";
    private static final String KEY_ANIMACOES = "animacoes_ligadas";
    private static final String KEY_GESTURE_SEARCH = "gesture_search";
    private static final String KEY_ROTINAS = "rotinas";
    // What the routines mode left applied on the phone, and what it found there:
    // the same idea as the wallpaper color below, because a phone left silent is
    // worse than a wallpaper left in the wrong shade.
    // The Do Not Disturb state is not here: it lives in ModoEstado's own file,
    // because an imported settings file replaces these preferences whole and the
    // phone would be left silent with no record of how to undo it.

    // Phase 1 of the weekly routines: the active text and the draft due at
    // midnight are separate keys, because a save must not change the schedule
    // already running. The old KEY_ROTINAS stays readable until the migration in
    // a later phase.
    private static final String KEY_ROTINAS_ATIVA = "rotinas_ativa";
    private static final String KEY_ROTINAS_RASCUNHO = "rotinas_rascunho";
    private static final String KEY_ROTINAS_RASCUNHO_EM = "rotinas_rascunho_em";
    private static final String KEY_ROTINAS_RASCUNHO_FALHOU = "rotinas_rascunho_falhou";
    private static final String KEY_ROTINAS_LIGADAS = "rotinas_ligadas";
    private static final String KEY_ROTINAS_COTA_BLOCOS = "rotinas_cota_blocos";
    private static final String KEY_ROTINAS_COTA_ROTINAS = "rotinas_cota_rotinas";
    private static final String KEY_ROTINAS_COTA_UNICA = "rotinas_cota_unica";
    private static final String KEY_ROTINAS_COTA_EXTRAS = "rotinas_cota_extras";
    private static final String KEY_ROTINAS_AJUSTES = "rotinas_ajustes";
    private static final String KEY_ROTINAS_SKIP = "rotinas_skip";
    private static final String KEY_ROTINAS_AVISO_DND = "rotinas_aviso_dnd";
    private static final String KEY_ROTINAS_PAUSA_INICIO = "rotinas_pausa_inicio";
    private static final String KEY_ROTINAS_PAUSA_FIM = "rotinas_pausa_fim";
    private static final String KEY_ROTINAS_PAUSA_EXTENSOES = "rotinas_pausa_extensoes";
    private static final String KEY_ROTINAS_PAUSA_EDICOES = "rotinas_pausa_edicoes";
    private static final String KEY_ROTINAS_PAUSA_ANTERIOR_FIM = "rotinas_pausa_anterior_fim";

    /** Font scales offered in settings, from smallest to largest. */
    public static final float[] FONT_SCALES = {1.0f, 1.2f, 1.45f, 1.75f, 2.1f};

    private final SharedPreferences prefs;

    public Prefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------- dominant hand (left/right)

    public String getDominantHand() {
        return prefs.getString(KEY_ALIGNMENT, ALIGN_RIGHT);
    }

    public void setDominantHand(String value) {
        prefs.edit().putString(KEY_ALIGNMENT, value).apply();
    }

    // ------------------------------------------------------------ wallpaper

    /** Should the device wallpaper follow the app color? */
    public boolean isWallpaperFollowingColor() {
        return prefs.getBoolean(KEY_WALLPAPER_FOLLOWS_COLOR, false);
    }

    /** Commit, not apply: the write happens right before the wallpaper repaint,
     *  and apply would lose the write along with the process. */
    public void setWallpaperFollowingColor(boolean value) {
        prefs.edit().putBoolean(KEY_WALLPAPER_FOLLOWS_COLOR, value).commit();
    }

    /** The color this app last left on the wallpaper. Zero = never painted. */
    public int getAppliedWallpaperColor() {
        return prefs.getInt(KEY_APPLIED_WALLPAPER_COLOR, 0);
    }

    public void setAppliedWallpaperColor(int color) {
        prefs.edit().putInt(KEY_APPLIED_WALLPAPER_COLOR, color).commit();
    }

    // ------------------------------------------------------ vertical position

    public String getVerticalPosition() {
        return prefs.getString(KEY_VERTICAL_POSITION, VPOS_CENTER);
    }

    public void setVerticalPosition(String value) {
        prefs.edit().putString(KEY_VERTICAL_POSITION, value).apply();
    }

    // ---------------------------------------------------------- font scale

    public float getFontScale() {
        return prefs.getFloat(KEY_FONT_SCALE, 1.0f);
    }

    public void setFontScale(float value) {
        prefs.edit().putFloat(KEY_FONT_SCALE, value).apply();
    }

    // ------------------------------------------------------ colors and fonts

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

    // --------------------------------------------------------- clock format

    public String getClockFormat() {
        return prefs.getString(KEY_CLOCK_FORMAT, CLOCK_STACKED);
    }

    public void setClockFormat(String value) {
        prefs.edit().putString(KEY_CLOCK_FORMAT, value).apply();
    }

    // ---------------------------------------------------------- date format

    public String getDateFormat() {
        return prefs.getString(KEY_DATE_FORMAT, DATE_EXTENDED);
    }

    public void setDateFormat(String value) {
        prefs.edit().putString(KEY_DATE_FORMAT, value).apply();
    }

    // -------------------------------------------------------------- gestures

    /** Direction of the side gesture that opens recents. */
    @NonNull
    public GestureSettings.Horizontal getGestureRecents() {
        return GestureSettings.Horizontal.fromKey(prefs.getString(
                KEY_GESTURE_RECENTS, GestureSettings.Horizontal.BOTH.key()));
    }

    public void setGestureRecents(@NonNull GestureSettings.Horizontal value) {
        prefs.edit().putString(KEY_GESTURE_RECENTS, value.key()).apply();
    }

    /** Screen animations on/off. Default on. */
    public boolean isAnimacoesLigadas() {
        return prefs.getBoolean(KEY_ANIMACOES, true);
    }

    public void setAnimacoesLigadas(boolean value) {
        prefs.edit().putBoolean(KEY_ANIMACOES, value).apply();
    }

    // ---------------------------------------------------------------- routines

    /** The schedule text, exactly as the person typed it. Empty means no routine. */
    public String getRotinas() {
        return prefs.getString(KEY_ROTINAS, "");
    }

    public void setRotinas(String value) {
        prefs.edit().putString(KEY_ROTINAS, value).apply();
    }

    // ------------------------------------------------------ weekly routines

    /** The schedule in force; empty means routines were never set up. */
    public String getRotinasAtiva() {
        return prefs.getString(KEY_ROTINAS_ATIVA, "");
    }

    public void setRotinasAtiva(String value) {
        prefs.edit().putString(KEY_ROTINAS_ATIVA, value).apply();
    }

    /** The text saved to take over at midnight; empty means no draft. */
    public String getRotinasRascunho() {
        return prefs.getString(KEY_ROTINAS_RASCUNHO, "");
    }

    public void setRotinasRascunho(String value) {
        prefs.edit().putString(KEY_ROTINAS_RASCUNHO, value).apply();
    }

    public long getRotinasRascunhoEm() {
        return prefs.getLong(KEY_ROTINAS_RASCUNHO_EM, 0L);
    }

    public void setRotinasRascunhoEm(long millis) {
        prefs.edit().putLong(KEY_ROTINAS_RASCUNHO_EM, millis).apply();
    }

    /** A failed promotion is kept until the next save: no automatic retry. */
    public boolean isRotinasRascunhoFalhou() {
        return prefs.getBoolean(KEY_ROTINAS_RASCUNHO_FALHOU, false);
    }

    public void setRotinasRascunhoFalhou(boolean value) {
        prefs.edit().putBoolean(KEY_ROTINAS_RASCUNHO_FALHOU, value).apply();
    }

    public void clearRotinasRascunho() {
        prefs.edit()
                .remove(KEY_ROTINAS_RASCUNHO)
                .remove(KEY_ROTINAS_RASCUNHO_EM)
                .remove(KEY_ROTINAS_RASCUNHO_FALHOU)
                .apply();
    }

    /** Off means setup mode: no quota, no phrase, no pause lock. */
    public boolean isRotinasLigadas() {
        return prefs.getBoolean(KEY_ROTINAS_LIGADAS, false);
    }

    public void setRotinasLigadas(boolean value) {
        prefs.edit().putBoolean(KEY_ROTINAS_LIGADAS, value).apply();
    }

    /** The block edit log, in the {@code CotaBlocos} line format. */
    public String getRotinasCotaBlocos() {
        return prefs.getString(KEY_ROTINAS_COTA_BLOCOS, "");
    }

    public void setRotinasCotaBlocos(String value) {
        prefs.edit().putString(KEY_ROTINAS_COTA_BLOCOS, value).apply();
    }

    /** The routine edit log, in the {@code CotaRotinas} line format. */
    public String getRotinasCotaRotinas() {
        return prefs.getString(KEY_ROTINAS_COTA_ROTINAS, "");
    }

    public void setRotinasCotaRotinas(String value) {
        prefs.edit().putString(KEY_ROTINAS_COTA_ROTINAS, value).apply();
    }

    /** The unified routine-change log, in the {@code CotaUnica} line format. */
    public String getRotinasCotaUnica() {
        return prefs.getString(KEY_ROTINAS_COTA_UNICA, "");
    }

    public void setRotinasCotaUnica(String value) {
        prefs.edit().putString(KEY_ROTINAS_COTA_UNICA, value).apply();
    }

    /** The extras record, in the {@code CotaUnica.Extras} line format. */
    public String getRotinasCotaExtras() {
        return prefs.getString(KEY_ROTINAS_COTA_EXTRAS, "");
    }

    public void setRotinasCotaExtras(String value) {
        prefs.edit().putString(KEY_ROTINAS_COTA_EXTRAS, value).apply();
    }

    /** Day adjustments and swaps, in the {@code Ajustes} line format. */
    public String getRotinasAjustes() {
        return prefs.getString(KEY_ROTINAS_AJUSTES, "");
    }

    public void setRotinasAjustes(String value) {
        prefs.edit().putString(KEY_ROTINAS_AJUSTES, value).apply();
    }

    /** Key of the occurrence skipped today, or empty. */
    public String getRotinasSkip() {
        return prefs.getString(KEY_ROTINAS_SKIP, "");
    }

    public void setRotinasSkip(String value) {
        prefs.edit().putString(KEY_ROTINAS_SKIP, value).apply();
    }

    /** The Do Not Disturb was changed by hand during a block and put back. */
    public boolean isRotinasAvisoDnd() {
        return prefs.getBoolean(KEY_ROTINAS_AVISO_DND, false);
    }

    public void setRotinasAvisoDnd(boolean value) {
        prefs.edit().putBoolean(KEY_ROTINAS_AVISO_DND, value).apply();
    }

    /** First day off, ISO `yyyy-MM-dd`; empty means no pause. */
    public String getRotinasPausaInicio() {
        return prefs.getString(KEY_ROTINAS_PAUSA_INICIO, "");
    }

    public void setRotinasPausaInicio(String value) {
        prefs.edit().putString(KEY_ROTINAS_PAUSA_INICIO, value).apply();
    }

    /** Last day off, ISO `yyyy-MM-dd`; empty means no pause. */
    public String getRotinasPausaFim() {
        return prefs.getString(KEY_ROTINAS_PAUSA_FIM, "");
    }

    public void setRotinasPausaFim(String value) {
        prefs.edit().putString(KEY_ROTINAS_PAUSA_FIM, value).apply();
    }

    public int getRotinasPausaExtensoes() {
        return prefs.getInt(KEY_ROTINAS_PAUSA_EXTENSOES, 0);
    }

    public void setRotinasPausaExtensoes(int value) {
        prefs.edit().putInt(KEY_ROTINAS_PAUSA_EXTENSOES, value).apply();
    }

    public int getRotinasPausaEdicoes() {
        return prefs.getInt(KEY_ROTINAS_PAUSA_EDICOES, 0);
    }

    public void setRotinasPausaEdicoes(int value) {
        prefs.edit().putInt(KEY_ROTINAS_PAUSA_EDICOES, value).apply();
    }

    /** End of the previous pause, for the cooldown; empty means none. */
    public String getRotinasPausaAnteriorFim() {
        return prefs.getString(KEY_ROTINAS_PAUSA_ANTERIOR_FIM, "");
    }

    public void setRotinasPausaAnteriorFim(String value) {
        prefs.edit().putString(KEY_ROTINAS_PAUSA_ANTERIOR_FIM, value).apply();
    }

    // -------------------------------------------------------------- gestures

    /** Direction of the vertical gesture that opens search from Home. */
    @NonNull
    public GestureSettings.Vertical getGestureSearch() {
        return GestureSettings.Vertical.fromKey(prefs.getString(
                KEY_GESTURE_SEARCH, GestureSettings.Vertical.UP.key()));
    }

    public void setGestureSearch(@NonNull GestureSettings.Vertical value) {
        prefs.edit().putString(KEY_GESTURE_SEARCH, value.key()).apply();
    }
}
