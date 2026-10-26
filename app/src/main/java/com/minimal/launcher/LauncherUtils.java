package com.minimal.launcher;

import android.content.Context;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;

/**
 * Screen measurements the launcher adapts to: how many favorites fit, the
 * usable space and how much the typography grows or shrinks. The automatic
 * compensation is multiplied by the user's preference.
 */
public final class LauncherUtils {

  /** How many favorites fit, from 5 to 14. */
  public static final int FAVORITES_MIN = 5;
  public static final int FAVORITES_MAX = 14;

  /**
   * Reference height, in dp, at which the typography stays as written in the
   * resources. Screens above it shrink; below it, they grow. The factor is
   * always near 1: sp is already density independent, so density does not
   * enter.
   */
  private static final float REFERENCE_HEIGHT_DP = 800f;

  /** How much the typography may vary on its own. */
  private static final float FONT_FACTOR_MIN = 0.92f;
  private static final float FONT_FACTOR_MAX = 1.30f;

  /**
   * Fraction of the usable height taken by the time and date block. 28% leaves
   * slack over the requested 20% and still leaves a third of the screen for the
   * list. The block is the band, not the ink: "21:41" hits the width limit
   * before the height one.
   */
  private static final float HEADER_FRACTION = 0.28f;

  /** Slack below the list: bottom padding and navigation bar inset. */
  private static final float BOTTOM_CHROME_DP = 28f;

  private LauncherUtils() {
  }

  private static int usableHeightPx(@NonNull Context context) {
    return context.getResources().getDisplayMetrics().heightPixels;
  }

  /**
   * Height left for the content after the insets and the root padding. That is
   * where Home starts from; the physical height includes bars the content
   * cannot use.
   */
  public static int contentHeightPx(int windowHeightPx, int paddingTopPx, int paddingBottomPx) {
    return Math.max(0, windowHeightPx - Math.max(0, paddingTopPx) - Math.max(0, paddingBottomPx));
  }

  /**
   * Height of the time and date block: 28% of the usable space, between the
   * minimum that still shows date and clock and the maximum that does not
   * swallow the list. When the maximum does not fit, the minimum wins — the
   * list is what scrolls.
   */
  public static int headerHeightPx(int contentHeightPx, int minHeaderPx, int maxHeaderPx) {
    if (contentHeightPx <= 0) {
      return Math.max(0, minHeaderPx);
    }
    int desired = Math.round(contentHeightPx * HEADER_FRACTION);
    return Math.max(0, Math.max(minHeaderPx, Math.min(maxHeaderPx, desired)));
  }

  /**
   * How many favorites to show. Never fewer than the minimum, never more than
   * the total, never more than the ceiling. When the minimum does not fit, the
   * list scrolls.
   */
  public static int favoritesToShow(int fitCount, int total, int min, int max) {
    int clamped = Math.max(min, Math.min(max, fitCount));
    return Math.max(0, Math.min(total, clamped));
  }

  /** The list scrolls only when not even the minimum number of rows fits the remaining space. */
  public static boolean favoritesListScrolls(int fitCount, int total, int min) {
    return fitCount < min && total > fitCount;
  }

  /**
   * Space to reserve at the bottom: navigation bar or keyboard, whichever is
   * larger, plus the slack. Adding both would subtract the same area twice.
   */
  public static int bottomInsetPx(int barsBottomPx, int imeBottomPx, int extraBottomPx) {
    int bars = Math.max(0, barsBottomPx);
    int ime = Math.max(0, imeBottomPx);
    int extra = Math.max(0, extraBottomPx);
    return Math.max(bars, ime) + extra;
  }

  /**
   * Does the written-out date fit the width at the autoSize floor? If not, Home
   * uses the numeric one for that layout only, without changing the saved
   * preference.
   */
  public static boolean useNumericDate(boolean numericPreferred,
                                       float extendedWidthPx,
                                       float availableWidthPx) {
    return numericPreferred || extendedWidthPx > availableWidthPx;
  }

  /**
   * The screen's longest edge, in pixels. That is what the typography measures,
   * not the current height: rotating the device would change the height, not
   * the edge. In portrait the long edge is the height itself, so nothing
   * changes.
   */
  private static int longestEdgePx(@NonNull Context context) {
    DisplayMetrics metrics = context.getResources().getDisplayMetrics();
    return Math.max(metrics.widthPixels, metrics.heightPixels);
  }

  /**
   * Automatic typographic factor for the screen: ratio between the reference
   * height and the real size, clamped — 640dp gets 1.25, 1000dp gets 0.92.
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
   * Final text scale: automatic from the device, multiplied by the preference.
   * That is the value that shows up in every setTextSize.
   */
  public static float getFontScale(@NonNull Context context) {
    return getFontFactor(context) * new Prefs(context).getFontScale();
  }

  /**
   * Estimate of the favorites ceiling from the physical screen size. Home no
   * longer uses this value to draw; it stays for the search menu's limit, which
   * needs a ceiling, not the exact number Home shows.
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
