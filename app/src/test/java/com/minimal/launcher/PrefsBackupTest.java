package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** The backup format: one key per line, with the type in front. */
public class PrefsBackupTest {

    @Test
    public void roundTripKeepsTheTypes() {
        Map<String, Object> before = new HashMap<>();
        before.put("color_combo", 2);
        before.put("font_scale", 1.45f);
        before.put("wallpaper_solidario", true);
        before.put("favorites", "com.a/b\ncom.c/d");

        Map<String, Object> after = PrefsBackup.parse(PrefsBackup.serialize(before));

        assertEquals(2, after.get("color_combo"));
        assertEquals(1.45f, after.get("font_scale"));
        assertEquals(true, after.get("wallpaper_solidario"));
        assertEquals("com.a/b\ncom.c/d", after.get("favorites"));
    }

    @Test
    public void tabInsideTheValueDoesNotBreakTheLine() {
        Map<String, Object> before = new HashMap<>();
        before.put("favorites", "com.a/b\tcom.c/d");

        Map<String, Object> after = PrefsBackup.parse(PrefsBackup.serialize(before));

        assertEquals("com.a/b\tcom.c/d", after.get("favorites"));
    }

    @Test
    public void brokenLineIsSkipped() {
        Map<String, Object> values = PrefsBackup.parse(
                "# a comment\n"
                        + "junk\n"
                        + "s\tcolor_combo\t2\n"
                        + "i\tfont\tnot_a_number\n");

        assertEquals(1, values.size());
        assertEquals("2", values.get("color_combo"));
    }

    @Test
    public void emptyTextHasNothing() {
        assertTrue(PrefsBackup.parse("").isEmpty());
        assertTrue(PrefsBackup.parse(null).isEmpty());
    }
}
