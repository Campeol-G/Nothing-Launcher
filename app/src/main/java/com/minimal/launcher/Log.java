package com.minimal.launcher;

/** App log: the wallpaper is silent by nature, and startup needs to leave a
 *  trace of who it ran for. */
final class Log {

    private Log() {
    }

    private static final String TAG_WALLPAPER = "WALLPAPER";
    private static final String TAG_LAUNCHER = "LAUNCHER";

    static void painted(int color) {
        android.util.Log.i(TAG_WALLPAPER, "painted #" + Integer.toHexString(color));
    }

    static void refused(Throwable error) {
        android.util.Log.e(TAG_WALLPAPER, "refused: " + error);
    }

    /**
     * Startup, with the user and the preferences that were read.
     *
     * The user number matters: each profile on the device has its own
     * preferences, and a "virgin" screen in the morning may belong to another
     * profile.
     */
    static void started(int userId, String prefs, boolean restored) {
        android.util.Log.i(TAG_LAUNCHER, "user=" + userId
                + (restored ? " restored" : "")
                + " prefs=" + prefs);
    }
}
