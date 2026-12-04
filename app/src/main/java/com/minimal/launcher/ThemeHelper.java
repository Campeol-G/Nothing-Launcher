package com.minimal.launcher;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Applies the theme in a single place: solid background and text color (never
 * the wallpaper), edge-to-edge, system bars and insets. In night mode the
 * combos are inverted: one "comfortable" look serves both day and night.
 */
public final class ThemeHelper {

    private ThemeHelper() {
    }

    /**
     * Floor of the band reserved for the system gesture, in dp. The reported
     * inset measures only the bar, around 24dp, less than the area the system
     * treats as a gesture: without the floor the drag starts in the sensitive
     * zone and fights with it.
     */
    private static final int SYSTEM_GESTURE_MARGIN_DP = 48;

    /** Notice that the keyboard appeared or went away. */
    public interface KeyboardListener {
        void onKeyboardVisibilityChanged(boolean visible);
    }

    /** Must be called before super.onCreate. */
    public static void applyNightMode(@NonNull AppCompatActivity activity) {
        // Follows the system: colors are resolved by isDark(), which inverts the combo. Fixing dark/light would cut the palette.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    /**
     * Is the effective theme dark? It comes from the system night mode, not from
     * the combo color: every combo is light by definition, and it is inverting
     * them that produces the night look.
     */
    public static boolean isDark(@NonNull Context context) {
        int mode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Luminance (0.299R + 0.587G + 0.114B). Used in tests. */
    public static int getBrightness(int rgb) {
        int r = Color.red(rgb);
        int g = Color.green(rgb);
        int b = Color.blue(rgb);
        return (int) (0.299 * r + 0.587 * g + 0.114 * b);
    }

    public static int getHomeBackgroundColor(@NonNull Context context) {
        return current(context).home.background;
    }

    public static int getHomeForegroundColor(@NonNull Context context) {
        return current(context).home.text;
    }

    public static int getSearchBackgroundColor(@NonNull Context context) {
        return current(context).bar.background;
    }

    public static int getSearchForegroundColor(@NonNull Context context) {
        return current(context).bar.text;
    }

    public static int getSearchBarBorderColor(@NonNull Context context) {
        return current(context).bar.border;
    }

    /**
     * Search placeholder. It keeps the recessed tone, but never below 4.5:1:
     * against a dark background the color is pulled toward the real text. In
     * daylight the value from the file applies.
     */
    public static int getSearchPlaceholderColor(@NonNull Context context) {
        ColorCombo.Combo combo = current(context);
        if (getBrightness(combo.bar.background) >= 128) {
            return combo.bar.placeholder;
        }
        return blend(combo.bar.placeholder, combo.bar.text, 0.40f);
    }

    /**
     * The combination as it reads right now. Combos that are dark by nature — the
     * OLED one — are not inverted, they swap faces: the light one declared by day,
     * the dark one at night. A light combo has no night face, so night inverts it.
     */
    @NonNull
    private static ColorCombo.Combo current(@NonNull Context context) {
        ColorCombo.Combo combo = ColorCombo.get(new Prefs(context).getColorCombo());
        if (isDark(context)) {
            return combo.day != null ? combo : combo.inverted();
        }
        // Without this swap, an OLED panel would be black under daylight.
        return combo.day != null ? combo.day : combo;
    }

    /**
     * Is the screen the user is looking at dark? Either one suffices: the system
     * night mode, or a combo that is dark by nature. The bar icons depend on
     * this — light icons over black vanish.
     */
    public static boolean isDarkSurface(@NonNull Context context) {
        return ColorCombo.isDarkNative(new Prefs(context).getColorCombo()) || isDark(context);
    }

    /** Linear blend of from toward to. */
    private static int blend(int from, int to, float amount) {
        int a = from & 0x00FFFFFF;
        int b = to & 0x00FFFFFF;
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * amount);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * amount);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Paints the whole screen: background and text color of the TextViews in the tree. */
    public static void paint(@NonNull Context context, @NonNull View root, boolean isSearch) {
        if (isSearch) {
            root.setBackgroundColor(getSearchBackgroundColor(context));
            paintSearchTree(root, getSearchForegroundColor(context));
        } else {
            root.setBackgroundColor(getHomeBackgroundColor(context));
            paintTree(root, getHomeForegroundColor(context));
        }
    }

    /**
     * Paints the screen and the window around it. The window too, because the
     * windowBackground inherited from AppCompat is a dark gray that is not the
     * color of any combo, and during the slide it is the window that appears
     * before the content.
     */
    public static void paint(@NonNull AppCompatActivity activity,
                             @NonNull View root,
                             boolean isSearch) {
        paint((Context) activity, root, isSearch);
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(
                isSearch
                        ? getSearchBackgroundColor(activity)
                        : getHomeBackgroundColor(activity)));
    }

    private static void paintTree(@NonNull View view, int foreground) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            if (text.getHint() != null) {
                text.setHintTextColor(foreground);
            }
            text.setTextColor(foreground);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                paintTree(group.getChildAt(index), foreground);
            }
        }
    }

    /** Same, but the search bar keeps the colors the activity set. */
    private static void paintSearchTree(@NonNull View view, int foreground) {
        if (view instanceof EditText) {
            // Search bar: the colors are set explicitly in the activity.
            return;
        }
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            text.setTextColor(foreground);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                paintSearchTree(group.getChildAt(index), foreground);
            }
        }
    }

    /**
     * Rounded rectangle with fill and border.
     * The inset is what makes the border visible at the right thickness.
     */
    public static Drawable createRoundedRectDrawable(@NonNull Context context,
                                                     int bgColor, int borderColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(context, 12));

        GradientDrawable border = new GradientDrawable();
        border.setColor(borderColor);
        border.setCornerRadius(dp(context, 12));
        border.setStroke(dp(context, 2), borderColor);

        Drawable[] layers = {border, bg};
        LayerDrawable result = new LayerDrawable(layers);
        int inset = dp(context, 2);
        result.setLayerInset(0, inset, inset, inset, inset);
        return result;
    }

    /**
     * Real edge-to-edge: the activity draws under the bars, which stay
     * transparent. The breathing room comes from the insets, with extra slack in
     * dp. The cutout joins the bars so the clock never sits under the camera.
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp) {
        applyInsets(activity, root, sideDp, topDp, bottomDp, null);
    }

    /**
     * Same thing, telling whoever needs it when the keyboard appears or goes
     * away. Search depends on it: the keyboard is a requirement of that screen,
     * and the notice comes from the insets, not from a timer — the only way to
     * see "it is rising".
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp,
                                   @Nullable KeyboardListener keyboardListener) {
        applyInsets(activity, root, sideDp, topDp, bottomDp, keyboardListener, false);
    }

    /**
     * Same thing, and also reserving the keyboard's space. Only search reserves:
     * there the keyboard is a requirement of the screen and covers it in both
     * directions. The reserved area is the larger of bar and keyboard, not their
     * sum: the keyboard already covers the navigation bar.
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp,
                                   @Nullable KeyboardListener keyboardListener,
                                   boolean reserveForKeyboard) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        final int side = dp(root, sideDp);
        final int top = dp(root, topDp);
        final int bottom = dp(root, bottomDp);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int keyboard = reserveForKeyboard
                    ? windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                    : 0;
            // The screen cutout sits on one side only in landscape, and content
            // centered in a box with padding would not land in the middle of the
            // screen. Taking the larger of both sides on both sides solves it,
            // and in portrait nothing changes.
            int lateral = Math.max(bars.left, bars.right) + side;
            view.setPadding(
                    lateral,
                    bars.top + top,
                    lateral,
                    LauncherUtils.bottomInsetPx(bars.bottom, keyboard, bottom));

            // The system gesture band is not the bar: under gesture navigation the bar is a thin handle and the sensitive area is much larger.
            if (view instanceof EdgeGestureLayout) {
                Insets gestures = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemGestures());
                Insets nav = windowInsets.getInsets(
                        WindowInsetsCompat.Type.navigationBars());
                int reported = Math.max(gestures.bottom, nav.bottom);
                ((EdgeGestureLayout) view).setBottomGestureExclusion(
                        Math.max(reported, dp(view, SYSTEM_GESTURE_MARGIN_DP)));
            }

            if (keyboardListener != null) {
                keyboardListener.onKeyboardVisibilityChanged(
                        windowInsets.isVisible(WindowInsetsCompat.Type.ime()));
            }
            return windowInsets;
        });
        root.requestApplyInsets();
    }

    /**
     * Immersive mode: the bars stay hidden and only appear when pulled from the
     * top or the bottom (BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE). That way
     * notifications keep showing up without special launcher access.
     */
    public static void applySystemBars(@NonNull AppCompatActivity activity) {
        Window window = activity.getWindow();
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        boolean dark = isDarkSurface(activity);

        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());

        controller.setAppearanceLightStatusBars(!dark);
        controller.setAppearanceLightNavigationBars(!dark);
    }

    public static int dp(@NonNull View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    public static int dp(@NonNull Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
