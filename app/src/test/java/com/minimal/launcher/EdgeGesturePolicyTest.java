package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The edge bands that belong to the system or to a fixed gesture. The arithmetic
 * lives outside the View so it can be tested without a device.
 */
public class EdgeGesturePolicyTest {

    private static final float DENSITY = 2.75f;
    private static final int HEIGHT = 2400;
    private static final int WIDTH = 1080;

    @Test public void topUsesEightPercentOfHeight() {
        assertEquals(192, EdgeGesturePolicy.topExclusionPx(HEIGHT, DENSITY));
    }

    @Test public void topHasTwentyFourDpFloor() {
        // Short screen: 8% would give less than the floor.
        assertEquals(66, EdgeGesturePolicy.topExclusionPx(200, DENSITY));
    }

    @Test public void touchAtTopEntersBand() {
        assertTrue(EdgeGesturePolicy.startsInTopExclusion(0f, HEIGHT, DENSITY));
        assertTrue(EdgeGesturePolicy.startsInTopExclusion(191f, HEIGHT, DENSITY));
        assertFalse(EdgeGesturePolicy.startsInTopExclusion(192f, HEIGHT, DENSITY));
    }

    @Test public void sidesUseEightPercentOfWidth() {
        assertEquals(86, EdgeGesturePolicy.sideZonePx(WIDTH, DENSITY));
    }

    @Test public void sidesHaveTwentyFourDpFloor() {
        assertEquals(66, EdgeGesturePolicy.sideZonePx(320, DENSITY));
    }

    @Test public void touchAtLeftEdgeEntersBand() {
        assertTrue(EdgeGesturePolicy.startsInSideZone(0f, WIDTH, DENSITY));
        assertTrue(EdgeGesturePolicy.startsInSideZone(85f, WIDTH, DENSITY));
        assertFalse(EdgeGesturePolicy.startsInSideZone(86f, WIDTH, DENSITY));
    }

    @Test public void touchAtRightEdgeEntersBand() {
        assertTrue(EdgeGesturePolicy.startsInSideZone(1080f, WIDTH, DENSITY));
        assertTrue(EdgeGesturePolicy.startsInSideZone(995f, WIDTH, DENSITY));
        assertFalse(EdgeGesturePolicy.startsInSideZone(994f, WIDTH, DENSITY));
    }

    @Test public void centerDoesNotEnterSideBand() {
        assertFalse(EdgeGesturePolicy.startsInSideZone(540f, WIDTH, DENSITY));
    }

    @Test public void topOnlyBlocksDownward() {
        assertTrue(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, true, false));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, true, false));
    }

    @Test public void bottomOnlyBlocksUpward() {
        assertTrue(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, false, true));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, false, true));
    }

    @Test public void outsideBandsBlocksNothing() {
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, false, false));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, false, false));
    }
}
