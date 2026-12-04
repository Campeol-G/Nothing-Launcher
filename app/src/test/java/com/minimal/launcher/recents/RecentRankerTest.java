package com.minimal.launcher.recents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the screen does with the list of open apps after the system handed it
 * back.
 *
 * The order is now the system's, not the usage history, and dismissing is the
 * person's decision: the app stays out until they send it back.
 */
public class RecentRankerTest {

    private static Map<String, Long> dismissed(String... packages) {
        Map<String, Long> map = new java.util.LinkedHashMap<>();
        for (String p : packages) {
            map.put(p, 1000L);
        }
        return map;
    }

    @Test public void keepsTheSystemOrder() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"), result);
    }

    @Test public void hidesTheDismissedOne() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"),
                dismissed("com.android.chrome"), Collections.emptyMap());
        assertEquals(Arrays.asList("com.discord", "com.whatsapp"), result);
    }

    @Test public void hidingOneDoesNotTouchTheOthers() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b", "com.c"),
                dismissed("com.b"), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.c"), result);
    }

    @Test public void dismissedComesBackWhenDismissalIsGone() {
        // The counter-flow of "clear all": nothing is discarded anymore, so everything comes back.
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.b"), result);
    }

    @Test public void repeatedPackageAppearsOnceAtTheMostRecentPosition() {
        // The raw list may bring the same package twice (two tasks); the first
        // occurrence is the most recent task, which is the one the person wants.
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b", "com.a", "com.c"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.b", "com.c"), result);
    }

    @Test public void emptyListReturnsEmptyList() {
        assertTrue(RecentRanker.apply(Collections.emptyList(), Collections.emptyMap(), Collections.emptyMap()).isEmpty());
    }

    @Test public void reopenedAppComesBackAfterDismissal() {
        // The dismissal stores the INSTANT, not just the package: without it there
        // is no telling whether the task predates or postdates the removal.
        Map<String, Long> dismissedAt = new java.util.HashMap<>();
        dismissedAt.put("com.a", 1000L);
        // Task from before the dismissal (active 500): stays out.
        Map<String, Long> activeBefore = Collections.singletonMap("com.a", 500L);
        // The person reopened it afterwards (active 1500): it comes back on its own.
        Map<String, Long> activeAfter = Collections.singletonMap("com.a", 1500L);

        List<String> before = RecentRanker.apply(
                Arrays.asList("com.a"), dismissedAt, activeBefore);
        List<String> after = RecentRanker.apply(
                Arrays.asList("com.a"), dismissedAt, activeAfter);
        assertEquals(Collections.emptyList(), before);
        assertEquals(Collections.singletonList("com.a"), after);
    }
}
