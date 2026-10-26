package com.minimal.launcher.recents;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the screen does with the list of open apps after the system handed it
 * back.
 *
 * The task does not change when the app is reopened, so only the dismissal
 * instant tells whether the task that arrived predates the X or comes after it: a
 * dismissed and reopened app used to vanish from the list forever, without a
 * warning.
 */
public final class RecentRanker {

    private RecentRanker() {
    }

    /**
     * The list the screen shows: in the system's order, without duplicates (only
     * the most recent task of each package enters) and without whatever was
     * dismissed after being opened.
     *
     * @param dismissedAt  package → dismissal instant. Absent = never.
     * @param lastActiveAt package → instant the task was last active, the same
     *                     clock the system uses to sort.
     */
    @NonNull
    public static List<String> apply(@NonNull List<String> packages,
                                     @NonNull Map<String, Long> dismissedAt,
                                     @NonNull Map<String, Long> lastActiveAt) {
        Set<String> seen = new LinkedHashSet<>();
        List<String> result = new ArrayList<>(packages.size());
        for (String packageName : packages) {
            if (packageName == null || packageName.isEmpty()) {
                continue;
            }
            if (!seen.add(packageName)) {
                continue;
            }
            Long dismissed = dismissedAt.get(packageName);
            Long active = lastActiveAt.get(packageName);
            if (dismissed != null && (active == null || dismissed >= active)) {
                // The task predates the dismissal (or there is no instant to
                // compare): the person already asked to remove it, so the app
                // stays out.
                continue;
            }
            result.add(packageName);
        }
        return Collections.unmodifiableList(result);
    }
}
