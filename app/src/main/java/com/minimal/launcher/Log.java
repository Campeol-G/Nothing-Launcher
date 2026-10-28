package com.minimal.launcher;

/** App log: the wallpaper is silent by nature, and startup needs to leave a
 *  trace of who it ran for. */
public final class Log {

    private Log() {
    }

    private static final String TAG_WALLPAPER = "WALLPAPER";
    private static final String TAG_LAUNCHER = "LAUNCHER";
    private static final String TAG_MODO = "MODO";

    static void painted(int color) {
        android.util.Log.i(TAG_WALLPAPER, "painted #" + Integer.toHexString(color));
    }

    static void refused(Throwable error) {
        android.util.Log.e(TAG_WALLPAPER, "refused: " + error);
    }

    /**
     * The routine mode: what was applied to the phone and what was given back.
     *
     * It is logged because the failure that matters here is silent in both
     * directions — a phone left quiet, or a block that never turned on — and
     * neither shows up anywhere else in the system.
     */
    public static void modo(String mensagem) {
        android.util.Log.i(TAG_MODO, mensagem);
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
