package com.minimal.launcher;

import android.content.Context;
import android.content.Intent;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

import com.minimal.launcher.recents.RecentAppsActivity;

/**
 * Medidas da tela que o launcher se adapta: quantos favoritos cabem e o quanto
 * a tipografia cresce ou encolhe. A compensação automática é multiplicada
 * pela preferência do usuário.
 */
public final class LauncherUtils {

  /** Quantos favoritos cabem, de 5 a 14. */
  private static final int MAX = 14;
  private static final int MIN = 5;

  /**
   * Altura de referência, em dp, em que a tipografia fica como escrita nos
   * resources. Telas acima disso encolhem; abaixo, crescem. O fator é sempre
   * perto de 1: sp já é independente de densidade, então a densidade não entra.
   */
  private static final float REFERENCE_HEIGHT_DP = 800f;

  /** Quanto a tipografia pode variar sozinha. */
  private static final float FONT_FACTOR_MIN = 0.92f;
  private static final float FONT_FACTOR_MAX = 1.30f;

  /**
   * Fração da altura da tela ocupada pelo bloco de hora e data. 28% dá folga
   * sobre os 20% pedidos e sobra um terço de tela para a lista. O bloco é a
   * faixa, não a tinta: "21:41" esbarra no limite de largura antes do de altura.
   */
  private static final float HEADER_FRACTION = 0.28f;

  /** Folga abaixo da lista: padding de baixo e inset da barra de navegação. */
  private static final float BOTTOM_CHROME_DP = 28f;

  private LauncherUtils() {
  }

  private static int usableHeightPx(@NonNull Context context) {
    return context.getResources().getDisplayMetrics().heightPixels;
  }

  /** Altura do bloco de hora e data, em pixels. */
  public static int getHeaderHeightPx(@NonNull Context context) {
    return Math.round(usableHeightPx(context) * HEADER_FRACTION);
  }

  /**
   * A borda mais longa da tela, em pixels. É o que a tipografia mede, e não a
   * altura atual: deitar o aparelho mudaria a altura, não a borda. No vertical
   * a borda longa é a própria altura, então nada muda.
   */
  private static int longestEdgePx(@NonNull Context context) {
    DisplayMetrics metrics = context.getResources().getDisplayMetrics();
    return Math.max(metrics.widthPixels, metrics.heightPixels);
  }

  /**
   * Fator tipográfico automático da tela: razão entre a altura de referência e
   * o tamanho real, limitada — 640dp recebe 1.25, 1000dp recebe 0.92.
   */
  public static float getFontFactor(@NonNull Context context) {
    float density = context.getResources().getDisplayMetrics().density;
    float edgeDp = longestEdgePx(context) / density;
    if (edgeDp <= 0f) {
      return 1f;
    }
    float factor = REFERENCE_HEIGHT_DP / edgeDp;
    return Math.max(FONT_FACTOR_MIN, Math.min(FONT_FACTOR_MAX, factor));
  }

  /**
   * Escala final do texto: automático pelo aparelho, multiplicado pela
   * preferência. É este valor que aparece em todo setTextSize.
   */
  public static float getFontScale(@NonNull Context context) {
    return getFontFactor(context) * new Prefs(context).getFontScale();
  }

  /**
   * Quantos favoritos cabem na faixa de baixo da tela. Desconta a altura do
   * bloco de hora e data — fração fixa da tela — e divide o que sobra pela
   * altura de uma linha.
   */
  public static int getMaxFavorites(@NonNull Context context) {
    float density = context.getResources().getDisplayMetrics().density;
    float scale = getFontScale(context);

    float headerHeight = getHeaderHeightPx(context);
    float nameHeight = context.getResources().getDimension(R.dimen.app_name_size) * scale;
    float rowHeight = nameHeight
        + 2f * context.getResources().getDimension(R.dimen.app_row_padding);
    if (rowHeight <= 0f) {
      return MIN;
    }

    float gap = context.getResources().getDimension(R.dimen.clock_list_gap);
    float usable = usableHeightPx(context) - headerHeight - gap
        - BOTTOM_CHROME_DP * density;
    return Math.max(MIN, Math.min(MAX, (int) (usable / rowHeight)));
  }

  /**
   * Liga o arrasto horizontal que abre a tela de apps recentes. Fica aqui
   * porque as quatro telas precisam do mesmo gesto: se cada uma decidisse por
   * si, uma esqueceria faria o gesto parar de funcionar nela sem ninguém ver.
   */
  public static void bindRecentAppsGesture(@NonNull EdgeGestureLayout root) {
    // A direção do dedo é repassada para a activity: a mão dominante deixou de contar.
    root.setSideGesture(dragDirection -> root.getContext().startActivity(
        RecentAppsActivity.intentEnteringFrom(root.getContext(), dragDirection)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
  }
}
