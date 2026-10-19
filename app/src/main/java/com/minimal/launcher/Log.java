package com.minimal.launcher;

/** Log do app: o wallpaper é silencioso por natureza, e a largada precisa deixar
 *  rastro de com quem ela foi. */
final class Log {

    private Log() {
    }

    private static final String TAG_WALLPAPER = "WALLPAPER";
    private static final String TAG_LAUNCHER = "LAUNCHER";

    static void pintou(int cor) {
        android.util.Log.i(TAG_WALLPAPER, "pintado #" + Integer.toHexString(cor));
    }

    static void recusou(Throwable erro) {
        android.util.Log.e(TAG_WALLPAPER, "recusado: " + erro);
    }

    /**
     * A largada, com o usuário e as preferências lidas.
     *
     * O número do usuário importa: cada perfil do aparelho tem as suas
     * preferências, e uma tela "virgem" de manhã pode ser a de outro perfil.
     */
    static void iniciou(int userId, String prefs, boolean restaurou) {
        android.util.Log.i(TAG_LAUNCHER, "user=" + userId
                + (restaurou ? " restaurado" : "")
                + " prefs=" + prefs);
    }
}
