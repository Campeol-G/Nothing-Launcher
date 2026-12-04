package com.minimal.launcher;

/**
 * Where the single search result sits in the area left between the bar and the
 * keyboard. The center of the screen is the target; the keyboard rules when
 * there is no room.
 *
 * The visible block is centered by the layout inside a content area. The
 * translation below is the fine adjustment; when the content does not fit, the
 * content area grows and the ScrollView takes over, without translation.
 */
public final class SearchLayoutMath {

    private SearchLayoutMath() {
    }

    public static final class Placement {
        /** Minimum height of the content area, in px. */
        public final int viewHeight;
        /** Vertical offset of the visible block, in px. */
        public final float translationY;
        /** Did the content overflow the visible area and need to scroll? */
        public final boolean scrolls;
        /** Final center of the block, in px, relative to the window top. */
        public final int centerY;

        Placement(int viewHeight, float translationY, boolean scrolls, int centerY) {
            this.viewHeight = viewHeight;
            this.translationY = translationY;
            this.scrolls = scrolls;
            this.centerY = centerY;
        }
    }

    /**
     * @param availableTop    top of the usable area, already below the search bar.
     * @param availableBottom end of the usable area, already above the keyboard.
     * @param contentHeight   height of the visible block (result or hint).
     * @param screenCenterY   center of the window, the preferred target.
     * @param marginPx        minimum breathing room from the top and the keyboard.
     */
    public static Placement place(int availableTop,
                                  int availableBottom,
                                  int contentHeight,
                                  int screenCenterY,
                                  int marginPx) {
        int available = Math.max(0, availableBottom - availableTop);
        int height = Math.max(0, contentHeight);
        int margin = Math.max(0, marginPx);
        int withMargins = height + 2 * margin;
        boolean scrolls = withMargins > available;
        int viewHeight = Math.max(available, withMargins);

        int centerY;
        if (scrolls) {
            // No room to center: it starts at the top margin and the ScrollView
            // leaves the rest reachable.
            centerY = availableTop + margin + height / 2;
        } else {
            int minCenter = availableTop + margin + height / 2;
            int maxCenter = availableBottom - margin - height / 2;
            centerY = Math.max(minCenter, Math.min(maxCenter, screenCenterY));
        }

        // The block is centered in the content area; the translation takes it
        // from the center of that area to the desired center.
        float currentCenter = availableTop + viewHeight / 2f;
        return new Placement(viewHeight, centerY - currentCenter, scrolls, centerY);
    }
}
