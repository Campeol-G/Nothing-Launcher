package com.minimal.launcher.recents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What an "open" app is in the list.
 *
 * The system keeps the task even after the process dies and reads it back as an
 * open app: the dumpsys marks that ghost with sz=0, and a real task has at least
 * one activity.
 */
public class TaskListParserTest {

    @Test public void taskWithZeroActivitiesIsNotAnOpenApp() {
        // Text returned after an am force-stop: the task is still listed with the
        // package intact, but without an activity. The intent line is what gives
        // the parser the package — without it the test would pass for the wrong
        // reason.
        String output = "  * Recent #3: Task{f3c0be2 #1009 type=standard "
                + "A=10241:com.android.chrome U=0 visible=false mode=fullscreen sz=0}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}";

        assertEquals(Collections.emptyList(),
                TaskListParser.launchablePackages(output));
    }

    @Test public void taskWithActivitiesIsStillAnOpenApp() {
        String output = "  * Recent #1: Task{aaa #500 type=standard "
                + "A=10241:com.android.chrome U=0 mode=fullscreen sz=1}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}";

        assertEquals(Collections.singletonList("com.android.chrome"),
                TaskListParser.launchablePackages(output));
    }

    @Test public void ghostDoesNotComeBackAfterDismissOrClear() {
        // Closing, going back and finding the app again: filtered at the source,
        // the ghost shows up neither here nor after clearing everything.
        String output = "  * Recent #1: Task{a #1 type=standard A=10241:com.android.chrome "
                + "U=0 mode=fullscreen sz=0}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}\n"
                + "  * Recent #2: Task{b #2 type=standard A=10242:com.whatsapp "
                + "U=0 mode=fullscreen sz=1}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.whatsapp/.Main}";

        List<String> packages = TaskListParser.launchablePackages(output);

        assertEquals(Collections.singletonList("com.whatsapp"), packages);
        assertFalse(packages.contains("com.android.chrome"));
    }

    @Test public void taskWithoutSzIsStillRead() {
        // Old root or ROM without the field: a task without sz is treated as an
        // open app — it is not discarded for lack of information.
        String output = "  * Recent #1: Task{a #1 type=standard A=10241:com.android.chrome "
                + "U=0 mode=fullscreen}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}";

        assertEquals(Collections.singletonList("com.android.chrome"),
                TaskListParser.launchablePackages(output));
    }

    @Test public void theBlockHeaderHasNoSz() {
        // `sz` appears at the end of the Recent #N line. A detail line starting with
        // "sz" must not be mistaken for the block header.
        String output = "  * Recent #1: Task{a #1 type=standard A=10241:com.android.chrome "
                + "U=0 mode=fullscreen sz=1}\n"
                + "    sz=1\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}";

        assertEquals(Collections.singletonList("com.android.chrome"),
                TaskListParser.launchablePackages(output));
    }

    @Test public void realAppsAreStillRead() {
        // A guard against the new filter swallowing a real app by mistake.
        String output = "  * Recent #1: Task{a #1 type=standard A=10241:com.android.chrome "
                + "U=0 mode=fullscreen sz=1}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.android.chrome/.Main}\n"
                + "  * Recent #2: Task{c #2 type=standard A=10242:com.whatsapp "
                + "U=0 mode=fullscreen sz=2}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.whatsapp/.Main}";

        assertEquals(Arrays.asList("com.android.chrome", "com.whatsapp"),
                TaskListParser.launchablePackages(output));
    }

    @Test public void systemTaskStaysOut() {
        // The ghost filter must not become a loophole: home and recents stay out.
        String output = "  * Recent #1: Task{a #1 type=home A=10000:com.minimal.launcher "
                + "U=0 mode=fullscreen sz=1}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.minimal.launcher/.HomeActivity}\n"
                + "  * Recent #2: Task{c #2 type=recents A=10001:com.sec.android.app.launcher "
                + "U=0 mode=fullscreen sz=1}\n"
                + "    intent={act=android.intent.action.MAIN cmp=com.sec.android.app.launcher/.R}";

        assertTrue(TaskListParser.launchablePackages(output).isEmpty());
    }
}
