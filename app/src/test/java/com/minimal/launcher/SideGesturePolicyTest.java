package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * When the horizontal drag takes over the gesture.
 *
 * Outside the View so it can be tested: without that there is no way to guarantee
 * that the gesture anywhere on the screen does not steal the list's scrolling.
 */
public class SideGesturePolicyTest {

    // Test device density: 1080px wide at 2.156 is ~500dp.
    private static final float DENSITY = 2.156f;
    private static final float WIDTH = 1080f;
    private static final float SLOP = 17f; // ~8dp

    @Test public void sideDragAtScreenCenterTakesOver() {
        // The side band used to refuse this drag; today it is the normal path.
        assertTrue(SideGesturePolicy.assume(200f, 10f, SLOP));
    }

    @Test public void verticalDragDoesNotTakeOver() {
        // Scrolling the list and the gesture that opens search are not ours.
        assertFalse(SideGesturePolicy.assume(10f, 200f, SLOP));
    }

    @Test public void diagonalDragDoesNotTakeOver() {
        // On a diagonal there is no telling which way the person wanted to go.
        assertFalse(SideGesturePolicy.assume(100f, 100f, SLOP));
    }

    @Test public void horizontalDragEitherWayTakesOver() {
        // Ambidextrous: the length is measured on the displacement's absolute value.
        assertTrue(SideGesturePolicy.assume(-200f, 10f, SLOP));
        assertTrue(SideGesturePolicy.assume(200f, -10f, SLOP));
    }

    @Test public void dragUpToSlopDoesNotTakeOver() {
        // Below the slop it is still a touch: a trembling finger would open recents.
        assertFalse(SideGesturePolicy.assume(SLOP, 0f, SLOP));
    }

    @Test public void minTravelIsEightPercentOfWidth() {
        assertEquals(1080f * 0.08f,
                SideGesturePolicy.minTravelPx(WIDTH, DENSITY), 0.5f);
    }

    @Test public void minTravelHasThirtySixDpFloor() {
        // Narrow screen: 8% would give a drag too short to be on purpose.
        float narrow = 360f * DENSITY; // ~360dp wide
        assertEquals(36f * DENSITY, SideGesturePolicy.minTravelPx(narrow, DENSITY), 0.5f);
    }

    @Test public void floorDoesNotWinOnNormalScreen() {
        // On the test device 8% (86px) is worth more than 36dp (78px): the
        // percentage wins, not the floor.
        assertEquals(WIDTH * 0.08f,
                SideGesturePolicy.minTravelPx(WIDTH, DENSITY), 0.5f);
    }

    @Test public void onlyTriggersAboveMinTravel() {
        float minTravel = SideGesturePolicy.minTravelPx(WIDTH, DENSITY);
        assertFalse(SideGesturePolicy.triggers(minTravel - 1f, minTravel));
        assertTrue(SideGesturePolicy.triggers(minTravel, minTravel));
        assertTrue(SideGesturePolicy.triggers(minTravel + 50f, minTravel));
    }

    @Test public void travelUsesAbsoluteDisplacement() {
        // Dragging left also accumulates travel, like dragging right.
        float minTravel = SideGesturePolicy.minTravelPx(WIDTH, DENSITY);
        assertTrue(SideGesturePolicy.triggers(Math.abs(-200f), minTravel));
    }

    @Test public void screenGestureAppliesAwayFromRows() {
        // Empty space above, margins, footer: there is no app there, the gesture closes the screen.
        assertTrue(SideGesturePolicy.screenGestureApplies(false));
    }

    @Test public void dragOnRowDoesNotCloseScreen() {
        // A drag on top of an app belongs to the app: it leaves the list. If the
        // screen closed too, dismissing would not even use the 8% threshold.
        assertFalse(SideGesturePolicy.screenGestureApplies(true));
    }

    @Test public void crossingOriginCancelsGesture() {
        // Dragged right and went past the origin to the left: cancels.
        assertFalse(SideGesturePolicy.crossedOrigin(0f, true));
        assertTrue(SideGesturePolicy.crossedOrigin(-1f, true));
        assertFalse(SideGesturePolicy.crossedOrigin(1f, true));

        // The same for the left and for the vertical directions.
        assertFalse(SideGesturePolicy.crossedOrigin(0f, false));
        assertTrue(SideGesturePolicy.crossedOrigin(1f, false));
        assertFalse(SideGesturePolicy.crossedOrigin(-1f, false));
    }

    @Test public void currentDisplacementDecidesTrigger() {
        // The maximum travel already passed the threshold, but the finger went
        // back: releasing there must not open the screen.
        float minTravel = SideGesturePolicy.minTravelPx(WIDTH, DENSITY);
        float current = minTravel * 0.4f;
        assertFalse(SideGesturePolicy.triggers(current, minTravel));
        assertTrue(SideGesturePolicy.triggers(minTravel, minTravel));
    }
}
