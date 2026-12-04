package com.minimal.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * VelocityTracker's raw velocity carries the axis sign, not the gesture's. This
 * arithmetic isolates the sign so the spring does not pull the screen backwards.
 */
public class GestureVelocityTest {

    @Test public void upUsesNegativeVelocity() {
        assertEquals(2400f, GestureVelocity.alongDirection(
                -2400f, EdgeGestureLayout.DIRECTION_UP), 0.01f);
    }

    @Test public void downUsesPositiveVelocity() {
        assertEquals(1800f, GestureVelocity.alongDirection(
                1800f, EdgeGestureLayout.DIRECTION_DOWN), 0.01f);
    }

    @Test public void leftUsesNegativeVelocity() {
        assertEquals(1200f, GestureVelocity.alongDirection(
                -1200f, EdgeGestureLayout.DIRECTION_LEFT), 0.01f);
    }

    @Test public void rightUsesPositiveVelocity() {
        assertEquals(1200f, GestureVelocity.alongDirection(
                1200f, EdgeGestureLayout.DIRECTION_RIGHT), 0.01f);
    }

    @Test public void releasingAgainstDirectionDoesNotPush() {
        assertEquals(0f, GestureVelocity.alongDirection(
                900f, EdgeGestureLayout.DIRECTION_UP), 0.01f);
        assertEquals(0f, GestureVelocity.alongDirection(
                -900f, EdgeGestureLayout.DIRECTION_DOWN), 0.01f);
    }

    @Test public void unknownDirectionHasNoVelocity() {
        assertEquals(0f, GestureVelocity.alongDirection(1000f, 0), 0.01f);
    }
}
