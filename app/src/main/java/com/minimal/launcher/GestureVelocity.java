package com.minimal.launcher;

/**
 * The release velocity along the gesture direction, in px/s. VelocityTracker
 * returns the axis sign (up is negative); the spring expects the direction the
 * screen is going to move. Releasing against the direction counts as zero, never
 * as a push backwards.
 */
public final class GestureVelocity {

    private GestureVelocity() {
    }

    public static float alongDirection(float rawVelocity, int direction) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return Math.max(0f, rawVelocity);
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return Math.max(0f, -rawVelocity);
            default:
                return 0f;
        }
    }
}
