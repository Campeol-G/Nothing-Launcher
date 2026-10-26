package com.minimal.launcher;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

import java.io.IOException;

/** Paints the device wallpaper with the app background color. The lock screen and
 *  recents are system screens, out of reach for a third-party app; a solid color
 *  is the only lever over those gaps. */
public final class WallpaperHelper {

    private WallpaperHelper() {
    }

    private static final String TAG = "WALLPAPER";

    /** Repaints if needed; WallpaperPolicy decides whether the work is worth it. */
    public static void applyIfNeeded(@NonNull Context context) {
        Prefs prefs = new Prefs(context);
        int desired = ThemeHelper.getHomeBackgroundColor(context);
        int applied = prefs.getAppliedWallpaperColor();

        if (!WallpaperPolicy.shouldRepaint(prefs.isWallpaperFollowingColor(), desired, applied)) {
            return;
        }
        Bitmap screen = solidColorBitmap(context, desired);
        if (screen == null) {
            return;
        }
        try {
            // allowBackup = false: when on, the backup restores the old image over
            // the one just set, with no error at all.
            WallpaperManager.getInstance(context).setBitmap(screen, null, false);
            prefs.setAppliedWallpaperColor(desired);
            Log.painted(desired);
        } catch (IOException | SecurityException | IllegalStateException e) {
            // ROM without a wallpaper service, no permission, or confirmation
            // denied: the app keeps working, this is just one settings item.
            Log.refused(e);
        } finally {
            screen.recycle();
        }
    }

    /** Screen-sized bitmap, not a square: a smaller wallpaper is rejected by the
     *  render engine on some devices, without any exception. */
    private static Bitmap solidColorBitmap(@NonNull Context context, int color) {
        try {
            DisplayMetrics metrics = context.getResources().getDisplayMetrics();
            int width = Math.max(metrics.widthPixels, 1);
            int height = Math.max(metrics.heightPixels, 1);
            // RGB_565, not ARGB_8888: flat color, no alpha channel, and the cost
            // drops by half.
            Bitmap screen = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
            new Canvas(screen).drawColor(color);
            return screen;
        } catch (OutOfMemoryError ignored) {
            return null;
        }
    }
}
