package com.minimal.launcher;

import android.content.Context;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

/**
 * Medidas da tela que o launcher se adapta: quantos favoritos cabem, o espaço
 * útil e o quanto a tipografia cresce ou encolhe. A compensação automática é
 * multiplicada pela preferência do usuário.
 */
public final class LauncherUtils {

  /** Quantos favoritos cabem, de 5 a 14. */
  public static final int FAVORITES_MIN = 5;
  public static final int FAVORITES_MAX = 14;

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
   * Fração da altura útil ocupada pelo bloco de hora e data. 28% dá folga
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

  /**
   * Altura que sobra para o conteúdo depois dos insets e do padding da raiz.
   * É dela que a Home parte; a altura física inclui barras que o conteúdo não
   * pode usar.
   */
  public static int contentHeightPx(int windowHeightPx, int paddingTopPx, int paddingBottomPx) {
    return Math.max(0, windowHeightPx - Math.max(0, paddingTopPx) - Math.max(0, paddingBottomPx));
  }

  /**
   * @deprecated a Home calcula a altura com {@link #headerHeightPx(int, int, int)};
   *             este método só existe até a tela migrar.
   */
  @Deprecated
  public static int getHeaderHeightPx(@NonNull Context context) {
    return Math.round(usableHeightPx(context) * HEADER_FRACTION);
  }

  /**
   * Altura do bloco de hora e data: 28% do espaço útil, entre o mínimo que
   * ainda mostra data e relógio e o máximo que não engole a lista. Se o
   * máximo não couber, vence o mínimo — a lista é que rola.
   */
  public static int headerHeightPx(int contentHeightPx, int minHeaderPx, int maxHeaderPx) {
    if (contentHeightPx <= 0) {
      return Math.max(0, minHeaderPx);
    }
    int desired = Math.round(contentHeightPx * HEADER_FRACTION);
    return Math.max(0, Math.max(minHeaderPx, Math.min(maxHeaderPx, desired)));
  }

  /**
   * Quantos favoritos mostrar. Nunca menos que o mínimo, nunca mais que o
   * total, nunca mais que o teto. Quando o mínimo não cabe, a lista rola.
   */
  public static int favoritesToShow(int fitCount, int total, int min, int max) {
    int clamped = Math.max(min, Math.min(max, fitCount));
    return Math.max(0, Math.min(total, clamped));
  }

  /** A lista rola só quando nem o mínimo de linhas cabe no espaço restante. */
  public static boolean favoritesListScrolls(int fitCount, int total, int min) {
    return fitCount < min && total > fitCount;
  }

  /**
   * Espaço a reservar embaixo: barra de navegação ou teclado, o maior dos
   * dois, mais a folga. Somar os dois descontaria duas vezes a mesma área.
   */
  public static int bottomInsetPx(int barsBottomPx, int imeBottomPx, int extraBottomPx) {
    int bars = Math.max(0, barsBottomPx);
    int ime = Math.max(0, imeBottomPx);
    int extra = Math.max(0, extraBottomPx);
    return Math.max(bars, ime) + extra;
  }

  /**
   * A data por extenso cabe na largura no piso do autoSize? Se não, a Home usa
   * a numérica só naquele desenho, sem trocar a preferência gravada.
   */
  public static boolean useNumericDate(boolean numericPreferred,
                                       float extendedWidthPx,
                                       float availableWidthPx) {
    return numericPreferred || extendedWidthPx > availableWidthPx;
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
   * Estimativa do teto de favoritos pelo tamanho físico da tela. A Home não
   * usa mais este valor para desenhar; ele fica para o limite do menu da busca,
   * que precisa de um teto, não do número exato que a Home mostra.
   */
  public static int getMaxFavorites(@NonNull Context context) {
    float density = context.getResources().getDisplayMetrics().density;
    float scale = getFontScale(context);

    float headerHeight = usableHeightPx(context) * HEADER_FRACTION;
    float nameHeight = context.getResources().getDimension(R.dimen.app_name_size) * scale;
    float rowHeight = nameHeight
        + 2f * context.getResources().getDimension(R.dimen.app_row_padding);
    if (rowHeight <= 0f) {
      return FAVORITES_MIN;
    }

    float gap = context.getResources().getDimension(R.dimen.clock_list_gap);
    float usable = usableHeightPx(context) - headerHeight - gap
        - BOTTOM_CHROME_DP * density;
    return Math.max(FAVORITES_MIN, Math.min(FAVORITES_MAX, (int) (usable / rowHeight)));
  }
}
