package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The single result must sit as close to the center of the screen as possible,
 * but never behind the keyboard. The arithmetic is pure so it can be tested
 * without a window.
 */
public class SearchLayoutMathTest {

    private static final int TOP = 300;
    private static final int MARGIN = 24;

    @Test public void screenCenterWhenItFits() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOP, 1500, 200, 1200, MARGIN);

        assertEquals(1200, placement.centerY);
        assertEquals(1200, placement.viewHeight);
        assertEquals(300f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void sticksAboveKeyboardWhenCenterDoesNotFit() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOP, 1100, 200, 1200, MARGIN);

        // maxCenter = 1100 - 24 - 100.
        assertEquals(976, placement.centerY);
        assertEquals(276f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void sticksBelowBarWhenCenterWouldBeTooHigh() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                900, 2000, 200, 1000, MARGIN);

        // minCenter = 900 + 24 + 100.
        assertEquals(1024, placement.centerY);
        assertEquals(-426f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void contentThatDoesNotFitBecomesScroll() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOP, 1200, 1200, 750, MARGIN);

        // 1200 + 2*24 > 900: it starts at the top and scrolls.
        assertTrue(placement.scrolls);
        assertEquals(1248, placement.viewHeight);
        assertEquals(0f, placement.translationY, 0.01f);
        assertEquals(TOP + MARGIN + 600, placement.centerY);
    }

    @Test public void contentAtTheLimitStillDoesNotScroll() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOP, 1500, 1152, 1200, MARGIN);

        // 1152 + 48 == 1200: it fits exactly, with one margin on each side.
        assertFalse(placement.scrolls);
        assertEquals(1200, placement.viewHeight);
    }

    @Test public void screenWithoutHeightDoesNotBreak() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOP, TOP, 200, 1200, MARGIN);

        assertTrue(placement.scrolls);
        assertEquals(248, placement.viewHeight);
        assertEquals(0f, placement.translationY, 0.01f);
    }
}
