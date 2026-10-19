package com.minimal.launcher;

/** Log do wallpaper: a falha é silenciosa, e sem ele não dá para distinguir
 *  "não pintou" de "pintou e o aparelho ignorou". */
final class Log {

    private Log() {
    }

    private static final String TAG = "WALLPAPER";

    static void pintou(int cor) {
        android.util.Log.i(TAG, "pintado #" + Integer.toHexString(cor));
    }

    static void recusou(Throwable erro) {
        android.util.Log.e(TAG, "recusado: " + erro);
    }
}