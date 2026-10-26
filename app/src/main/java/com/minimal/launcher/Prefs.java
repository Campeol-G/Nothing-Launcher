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
    private static final String KEY_GESTURE_SEARCH = "gesture_search";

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
