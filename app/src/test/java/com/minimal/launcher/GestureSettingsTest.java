package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The preference is a text key in the backup; the rest of the app should only see
 * the enum. Testing the parse here keeps an old value from becoming the wrong
 * direction.
 */
public class GestureSettingsTest {

    @Test
    public void readsTheThreeRecentsDirections() {
        assertEquals(GestureSettings.Horizontal.LEFT,
                GestureSettings.Horizontal.fromKey("left"));
        assertEquals(GestureSettings.Horizontal.RIGHT,
                GestureSettings.Horizontal.fromKey("right"));
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey("both"));
    }

    @Test
    public void readsTheThreeSearchDirections() {
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey("up"));
        assertEquals(GestureSettings.Vertical.DOWN,
                GestureSettings.Vertical.fromKey("down"));
        assertEquals(GestureSettings.Vertical.BOTH,
                GestureSettings.Vertical.fromKey("both"));
    }

    @Test
    public void missingOrInvalidValueUsesTheDefault() {
        // Recents has always opened to both sides; search has always opened upward.
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey(null));
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey("anything"));
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey(null));
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey("sideways"));
    }

    @Test
    public void eachPreferenceAllowsOnlyItsDirections() {
        assertTrue(GestureSettings.Horizontal.LEFT.allowsLeft());
        assertFalse(GestureSettings.Horizontal.LEFT.allowsRight());

        assertFalse(GestureSettings.Horizontal.RIGHT.allowsLeft());
        assertTrue(GestureSettings.Horizontal.RIGHT.allowsRight());

        assertTrue(GestureSettings.Horizontal.BOTH.allowsLeft());
        assertTrue(GestureSettings.Horizontal.BOTH.allowsRight());

        assertTrue(GestureSettings.Vertical.UP.allowsUp());
        assertFalse(GestureSettings.Vertical.UP.allowsDown());

        assertFalse(GestureSettings.Vertical.DOWN.allowsUp());
        assertTrue(GestureSettings.Vertical.DOWN.allowsDown());

        assertTrue(GestureSettings.Vertical.BOTH.allowsUp());
        assertTrue(GestureSettings.Vertical.BOTH.allowsDown());
    }

    @Test
    public void storedKeyIsTheSameOneThatIsRead() {
        for (GestureSettings.Horizontal value : GestureSettings.Horizontal.values()) {
            assertEquals(value, GestureSettings.Horizontal.fromKey(value.key()));
        }
        for (GestureSettings.Vertical value : GestureSettings.Vertical.values()) {
            assertEquals(value, GestureSettings.Vertical.fromKey(value.key()));
        }
    }
}
