package com.minimal.launcher;

import androidx.annotation.NonNull;

/**
 * The three decisions of the horizontal drag, with no Android inside: travel
 * arithmetic, testable. They used to live in EdgeGestureLayout, where they could
 * not be tested, and their mistakes show up as the list not scrolling.
 */
public final class SideGesturePolicy {

    private SideGesturePolicy() {
    }

    /**
     * Axis lock, the same as the vertical drag. A diagonal drag does not say
     * which way to go, and getting it wrong is expensive: the wrong direction
     * opens the wrong screen.
     */
    public static final float AXIS_LOCK = 1.2f;

    /**
     * Fraction of the width the drag must cover. Measured on the width, not the
     * height: the gesture runs sideways. It used to be 18% and that was too far.
     */
    public static final float WIDTH_FRACTION = 0.08f;

    /**
     * Floor for the travel, in dp. It only protects the narrow screen, where 8%
     * would give a drag too short to hit on purpose.
     */
    public static final int FLOOR_DP = 36;

    /**
     * Does this displacement take the gesture? The axis lock is the same as the
     * vertical drag: a diagonal does not say which way to go, and getting it
     * wrong opens the wrong screen.
     *
     * @param dx horizontal displacement since the touch, with the sign of whichever comes first.
     * @param dy vertical displacement since the touch.
     * @param touchSlop how far the finger moves before the system calls it a drag.
     */
    public static boolean assume(float dx, float dy, float touchSlop) {
        if (Math.abs(dx) < Math.abs(dy) * AXIS_LOCK) {
            return false;
        }
        return Math.abs(dx) > touchSlop;
    }

    /**
     * Is the traveled drag enough? Distance only, never velocity: releasing hard
     * fires the gesture by accident, and the wrong gesture is worse than a late
     * one.
     *
     * @param travel the largest horizontal displacement traveled so far, in absolute value.
     */
    public static boolean triggers(float travel, float minTravelPx) {
        return travel >= minTravelPx;
    }

    /** The minimum travel in px, given the screen size and the density. */
    public static float minTravelPx(float widthPx, float density) {
        return Math.max(FLOOR_DP * density, widthPx * WIDTH_FRACTION);
    }

    /**
     * How far the finger has gone, in absolute value. This is what makes the
     * gesture ambidextrous: dragging left accumulates the same travel as right.
     */
    public static float travelOf(float dx) {
        return Math.abs(dx);
    }

    /**
     * Did the finger go back to the starting point or past it? Crossing the
     * origin is what cancels the gesture: the person asked to go back, not to
     * open the other side on the same touch.
     *
     * @param delta displacement since the point where the gesture took over.
     * @param positiveDirection true when the chosen direction is right or down.
     */
    public static boolean crossedOrigin(float delta, boolean positiveDirection) {
        return positiveDirection ? delta < 0f : delta > 0f;
    }

    /**
     * Does the side drag close the screen, or does it belong to a row that
     * started under it? In recents the same drag means two things: over an app it
     * removes the app from the list, away from the apps it closes the screen.
     *
     * @param startedOnRow the touch started on top of a row of the list.
     */
    public static boolean screenGestureApplies(boolean startedOnRow) {
        // With the row owning the gesture, the travel threshold does not even
        // enter: dismissing is a short gesture.
        return !startedOnRow;
    }

    /** The module text exists only to make the link explicit to the reader. */
    @NonNull
    @Override
    public String toString() {
        return "SideGesturePolicy{" + WIDTH_FRACTION + " of the width, floor " + FLOOR_DP + "dp}";
    }
}
