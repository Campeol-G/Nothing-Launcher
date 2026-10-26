package com.minimal.launcher;

/**
 * The edge bands that do not belong to the screen gesture: the top belongs to
 * the notification shade when pulled down, and the sides open search from
 * recents even with a scrollable list. The arithmetic stays outside the View so
 * it can be tested without a device.
 */
public final class EdgeGesturePolicy {

    /** Fraction of the height/width used for the edge bands. */
    private static final float BORDER_FRACTION = 0.08f;

    /** Floor in dp: on a small screen, 8% would give a band that is too thin. */
    private static final int FLOOR_DP = 24;

    private EdgeGesturePolicy() {
    }

    /** Height of the top band, in px, where a downward drag belongs to the system. */
    public static int topExclusionPx(int heightPx, float density) {
        return zonePx(heightPx, density);
    }

    /** Width of each side band, in px, where pulling up opens search. */
    public static int sideZonePx(int widthPx, float density) {
        return zonePx(widthPx, density);
    }

    private static int zonePx(int sizePx, float density) {
        int floor = Math.round(FLOOR_DP * Math.max(0f, density));
        int fraction = Math.round(Math.max(0, sizePx) * BORDER_FRACTION);
        return Math.max(floor, fraction);
    }

    /** Did the touch start in the top band? */
    public static boolean startsInTopExclusion(float rawY, int heightPx, float density) {
        if (heightPx <= 0) {
            return false;
        }
        return rawY < topExclusionPx(heightPx, density);
    }

    /** Did the touch start in one of the side bands? */
    public static boolean startsInSideZone(float rawX, int widthPx, float density) {
        if (widthPx <= 0) {
            return false;
        }
        int zone = sideZonePx(widthPx, density);
        return rawX < zone || rawX > widthPx - zone;
    }

    /**
     * Does the gesture direction belong to a system band? The top only blocks
     * downward; the bottom edge only blocks upward.
     */
    public static boolean systemZoneBlocks(int direction,
                                           boolean startedInTop,
                                           boolean startedInBottom) {
        if (direction == EdgeGestureLayout.DIRECTION_UP) {
            return startedInBottom;
        }
        if (direction == EdgeGestureLayout.DIRECTION_DOWN) {
            return startedInTop;
        }
        return false;
    }
}
