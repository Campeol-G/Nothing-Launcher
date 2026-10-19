package com.minimal.launcher;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

import java.io.IOException;

/** Pinta o wallpaper do aparelho com a cor de fundo do app. O bloqueio e o recents
 *  são telas do sistema, inalcançáveis por app de terceiro; a cor sólida é a única
 *  alavanca sobre esses vãos. */
public final class WallpaperHelper {

    private WallpaperHelper() {
    }

    private static final String TAG = "WALLPAPER";

    /** Repinta se for preciso; quem decide se vale o trabalho é WallpaperPolicy. */
    public static void aplicarSePrecisar(@NonNull Context context) {
        Prefs prefs = new Prefs(context);
        int pedida = ThemeHelper.getHomeBackgroundColor(context);
        int jaAplicada = prefs.getWallpaperAplicada();

        if (!WallpaperPolicy.deveRepintar(prefs.isWallpaperSolidario(), pedida, jaAplicada)) {
            return;
        }
        Bitmap tela = telaNaCor(context, pedida);
        if (tela == null) {
            return;
        }
        try {
            // allowBackup = false: ligado, o backup restaura a imagem antiga por
            // cima da que acabamos de pôr, sem erro nenhum.
            WallpaperManager.getInstance(context).setBitmap(tela, null, false);
            prefs.setWallpaperAplicada(pedida);
            Log.pintou(pedida);
        } catch (IOException | SecurityException | IllegalStateException e) {
            // ROM sem serviço de wallpaper, sem permissão, ou confirmação negada:
            // o app continua funcionando, é só um item das configurações.
            Log.recusou(e);
        } finally {
            tela.recycle();
        }
    }

    /** Bitmap do tamanho da tela, não um quadrado: wallpaper menor é recusado pelo
     *  motor de render em alguns aparelhos, sem exceção nenhuma. */
    private static Bitmap telaNaCor(@NonNull Context context, int cor) {
        try {
            DisplayMetrics metrics = context.getResources().getDisplayMetrics();
            int largura = Math.max(metrics.widthPixels, 1);
            int altura = Math.max(metrics.heightPixels, 1);
            // RGB_565, e não ARGB_8888: cor chapada, sem canal alfa, e o custo
            // cai pela metade.
            Bitmap tela = Bitmap.createBitmap(largura, altura, Bitmap.Config.RGB_565);
            new Canvas(tela).drawColor(cor);
            return tela;
        } catch (OutOfMemoryError ignored) {
            return null;
        }
    }
}