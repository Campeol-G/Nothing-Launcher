package com.minimal.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * When the app should repaint the device wallpaper.
 *
 * Android may show a confirmation dialog, and one on every color change would be
 * worse than the problem: it only repaints when the requested background differs.
 */
public class WallpaperPolicyTest {

    private static final int CREAM = 0xFFF4EFE3;
    private static final int BLACK = 0xFF000000;

    @Test public void disabledNeverRepaints() {
        assertFalse(WallpaperPolicy.shouldRepaint(false, CREAM, BLACK));
    }

    @Test public void enabledWithDifferentColorRepaints() {
        assertTrue(WallpaperPolicy.shouldRepaint(true, CREAM, BLACK));
    }

    @Test public void enabledWithSameColorDoesNotRepaint() {
        // Repainting the same would produce a dialog to change nothing.
        assertFalse(WallpaperPolicy.shouldRepaint(true, CREAM, CREAM));
    }

    @Test public void noPreviousColorAlwaysRepaints() {
        // First time: it is not known what is there, so it assumes there is something.
        assertTrue(WallpaperPolicy.shouldRepaint(true, CREAM, 0));
    }

    @Test public void onlyTheColorChannelsMatter() {
        // The wallpaper has no alpha: comparing alpha would make the same color
        // look different and repaint for nothing.
        assertFalse(WallpaperPolicy.shouldRepaint(true, 0xFFF4EFE3, 0x00F4EFE3));
    }
}
