package com.minimal.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * The two-screen pager arithmetic. The wrong sign here shows up as the
 * destination screen entering from the same side as the current one, and it is
 * hard to see in the code.
 */
public class SlideTransitionMathTest {

    private static final float SIZE = 1000f;

    @Test
    public void fingerRightPushesScreenRight() {
        assertEquals(250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_RIGHT, 250f), 0f);
        // The destination comes in from the left: it starts at -1000 and reaches 0.
        assertEquals(-750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_RIGHT, 250f, SIZE), 0f);
    }

    @Test
    public void fingerLeftPushesScreenLeft() {
        assertEquals(-250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_LEFT, 250f), 0f);
        // The destination comes in from the right: it starts at +1000 and reaches 0.
        assertEquals(750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_LEFT, 250f, SIZE), 0f);
    }

    @Test
    public void fingerUpPushesScreenUp() {
        assertEquals(-250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_UP, 250f), 0f);
        // The destination comes in from below: it starts at +1000 and reaches 0.
        assertEquals(750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_UP, 250f, SIZE), 0f);
    }

    @Test
    public void fingerDownPushesScreenDown() {
        assertEquals(250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_DOWN, 250f), 0f);
        // The destination comes in from above: it starts at -1000 and reaches 0.
        assertEquals(-750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_DOWN, 250f, SIZE), 0f);
    }

    @Test
    public void atTheEndCurrentIsOutAndDestinationInPlace() {
        assertEquals(SIZE, SlideTransitionMath.currentTranslation(
                EdgeGestureLayout.DIRECTION_RIGHT, SIZE), 0f);
        assertEquals(0f, SlideTransitionMath.previewTranslation(
                EdgeGestureLayout.DIRECTION_RIGHT, SIZE, SIZE), 0f);

        assertEquals(-SIZE, SlideTransitionMath.currentTranslation(
                EdgeGestureLayout.DIRECTION_UP, SIZE), 0f);
        assertEquals(0f, SlideTransitionMath.previewTranslation(
                EdgeGestureLayout.DIRECTION_UP, SIZE, SIZE), 0f);
    }

    @Test
    public void springVelocityFollowsTheScreenDirection() {
        assertEquals(800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_RIGHT, 800f), 0f);
        assertEquals(-800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_LEFT, 800f), 0f);
        assertEquals(-800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_UP, 800f), 0f);
        assertEquals(800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_DOWN, 800f), 0f);
    }
}
