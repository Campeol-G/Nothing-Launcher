package com.minimal.launcher;

/** Quando o app deve repintar o wallpaper. Fica separada do helper porque lá o
 *  Android entra: repintar pode mostrar um diálogo de confirmação do sistema. */
public final class WallpaperPolicy {

    private WallpaperPolicy() {
    }

    /** A máscara dos três canais de cor, sem o alpha. */
    private static final int CORES = 0x00FFFFFF;

    /** Deve repintar agora? Cor já aplicada igual a zero significa que não se sabe
     *  o que há no aparelho, então vale repintar. */
    public static boolean deveRepintar(boolean ligado, int corPedida, int corJaAplicada) {
        if (!ligado) {
            return false;
        }
        if (corJaAplicada == 0) {
            return true;
        }
        // Só os canais de cor: o wallpaper não tem alpha, e compará-lo faria a mesma cor parecer diferente a cada vez.
        return (corPedida & CORES) != (corJaAplicada & CORES);
    }
}