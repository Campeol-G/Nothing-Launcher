package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LauncherUtilsTest {

    @Test public void usableHeightSubtractsInsets() {
        assertEquals(2250, LauncherUtils.contentHeightPx(2400, 100, 50));
    }

    @Test public void usableHeightNeverNegative() {
        assertEquals(0, LauncherUtils.contentHeightPx(100, 80, 80));
    }

    @Test public void headerUsesTwentyEightPercent() {
        assertEquals(134, LauncherUtils.headerHeightPx(480, 60, 400));
    }

    @Test public void headerRespectsMinAndMax() {
        assertEquals(60, LauncherUtils.headerHeightPx(100, 60, 400));
        assertEquals(400, LauncherUtils.headerHeightPx(2000, 60, 400));
    }

    @Test public void minWinsWhenMaxDoesNotFit() {
        // Impossible band: the list is what scrolls, not the clock that vanishes.
        assertEquals(60, LauncherUtils.headerHeightPx(100, 60, 40));
    }

    @Test public void showsOnlyFavoritesThatFit() {
        assertEquals(7, LauncherUtils.favoritesToShow(7, 10, 5, 14));
    }

    @Test public void showsMinAndScrollsWhenMinDoesNotFit() {
        assertEquals(5, LauncherUtils.favoritesToShow(2, 10, 5, 14));
        assertTrue(LauncherUtils.favoritesListScrolls(2, 10, 5));
    }

    @Test public void showsAllWhenFewerThanMin() {
        assertEquals(3, LauncherUtils.favoritesToShow(2, 3, 5, 14));
        assertTrue(LauncherUtils.favoritesListScrolls(2, 3, 5));
    }

    @Test public void respectsCeilingOfFourteen() {
        assertEquals(14, LauncherUtils.favoritesToShow(20, 30, 5, 14));
    }

    @Test public void listDoesNotScrollWhenEverythingFits() {
        assertFalse(LauncherUtils.favoritesListScrolls(7, 10, 5));
        assertFalse(LauncherUtils.favoritesListScrolls(7, 5, 5));
    }

    @Test public void keyboardDoesNotAddToNavigationBar() {
        assertEquals(900 + 10, LauncherUtils.bottomInsetPx(48, 900, 10));
        assertEquals(48 + 10, LauncherUtils.bottomInsetPx(48, 0, 10));
        assertEquals(900 + 10, LauncherUtils.bottomInsetPx(0, 900, 10));
    }

    @Test public void numericDateWhenExtendedDoesNotFitAtFloor() {
        assertTrue(LauncherUtils.useNumericDate(false, 500f, 400f));
        assertFalse(LauncherUtils.useNumericDate(false, 400f, 400f));
        assertTrue(LauncherUtils.useNumericDate(true, 10f, 400f));
    }

    @Test public void referenceScreensProduceNoNegativeBand() {
        int[] heights = {480, 640, 914, 320, 360, 411};
        float[] scales = {1.0f, 1.3f, 2.1f};
        for (int height : heights) {
            for (float scale : scales) {
                int row = Math.round(22f * scale + 2f * 10f);
                int content = LauncherUtils.contentHeightPx(height, 24, 48);
                int min = 20 + 2 * 24;
                int max = content - 20 - row;
                int header = LauncherUtils.headerHeightPx(content, min, max);
                assertTrue(header >= Math.min(min, max));
                assertTrue(header - 20 > 0);
            }
        }
    }
}
