package com.minimal.launcher.recents;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The single rule that keeps the launcher from killing itself.
 *
 * Without this test the failure is a crash that only shows up with Shizuku
 * enabled: the X on the launcher's own row kills the process drawing the screen.
 */
public class TaskKillGuardTest {

    private static final String SELF = "com.minimal.launcher";

    @Test public void doesNotKillTheLauncherItself() {
        assertFalse(ShizukuTaskKiller.canKill(SELF, SELF));
    }

    @Test public void killsOtherApps() {
        assertTrue(ShizukuTaskKiller.canKill("com.zhiliaoapp.musically", SELF));
        assertTrue(ShizukuTaskKiller.canKill("com.android.chrome", SELF));
    }

    @Test public void emptyPackageIsNotKilled() {
        assertFalse(ShizukuTaskKiller.canKill("", SELF));
    }
}
