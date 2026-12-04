package com.minimal.launcher;

/** When the app should repaint the wallpaper. It stays separate from the helper
 *  because Android is involved there: repainting can show a system confirmation
 *  dialog. */
public final class WallpaperPolicy {

    private WallpaperPolicy() {
    }

    /** Mask of the three color channels, without alpha. */
    private static final int COLOR_CHANNELS = 0x00FFFFFF;

    /** Should it repaint now? An applied color of zero means the app does not
     *  know what is on the device, so repainting is worth it. */
    public static boolean shouldRepaint(boolean enabled, int desiredColor, int appliedColor) {
        if (!enabled) {
            return false;
        }
        if (appliedColor == 0) {
            return true;
        }
        // Color channels only: the wallpaper has no alpha, and comparing it would make the same color look different every time.
        return (desiredColor & COLOR_CHANNELS) != (appliedColor & COLOR_CHANNELS);
    }
}
