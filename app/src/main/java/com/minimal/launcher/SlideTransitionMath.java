package com.minimal.launcher;

/**
 * The pager's sign convention: the current screen leaves in the finger's
 * direction and the destination comes in from the opposite side. No Android
 * inside, so all four directions can be tested.
 */
public final class SlideTransitionMath {

    private SlideTransitionMath() {
    }

    /** Translation of the current screen, in px, for the finger's direction. */
    public static float currentTranslation(int direction, float distance) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return distance;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return -distance;
            default:
                return 0f;
        }
    }

    /**
     * Preview translation, in px. It starts off screen on the opposite side and
     * reaches zero when {@code distance == size}.
     */
    public static float previewTranslation(int direction, float distance, float size) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return distance - size;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return size - distance;
            default:
                return 0f;
        }
    }

    /**
     * Release velocity in the screen axis' sign, for the spring. The input is
     * always positive, along the gesture direction; the current screen and the
     * preview move together to the same side.
     */
    public static float signedVelocity(int direction, float velocity) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return velocity;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return -velocity;
            default:
                return 0f;
        }
    }
}
