package com.minimal.launcher.recents;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The list of apps open now, taken from `dumpsys activity recents`.
 *
 * There is no public API for tasks: Shizuku runs the command with the shell
 * identity and returns the text, and the price is depending on the format of a
 * human-readable output — hence the class being pure and returning empty instead
 * of throwing.
 *
 * Each block is a `* Recent #n: Task{...}`, with the activity's component
 * inside; the block order already goes from the most recent app to the oldest.
 */
final class TaskListParser {

    /** What the system calls a task that is not an open app: the launcher and recents. */
    private static final Set<String> NON_APP_TASK_TYPES = Set.of("home", "recents");

    private static final String BLOCK_PREFIX = "* Recent #";
    /** Launcher in any role: it is not an app the person opened. */
    private static final String OUR_PACKAGE = "com.minimal.launcher";
    private static final String TYPE_KEY = "type=";
    private static final String COMPONENT_KEY = "mActivityComponent=";
    private static final String COMPONENT_FALLBACK_KEY = "cmp=";
    private static final String LAST_ACTIVE_KEY = "lastActiveTime=";

    /**
     * How many activities the task has. Zero = ghost task of a closed app: `sz` is
     * the last field of the line and the line closes with a brace, so the value
     * must lose the brace before becoming a number, otherwise "0}" goes through.
     */
    private static final String SIZE_KEY = "sz=";

    private TaskListParser() {
    }

    /**
     * Packages of the open apps, from most recent to oldest, one per app.
     * `type=home` and `type=recents` are filtered out, and the launcher is filtered
     * out by package (it opens a `type=standard` task like any other app).
     *
     * @return immutable list, empty if the format is not recognized
     */
    @NonNull
    static List<String> launchablePackages(@Nullable String dumpsysOutput) {
        return recentTasks(dumpsysOutput).packages;
    }

    /** One system task: the package and when it was last active. */
    static final class Task {
        final String packageName;
        final long lastActiveTime;

        Task(@NonNull String packageName, long lastActiveTime) {
            this.packageName = packageName;
            this.lastActiveTime = lastActiveTime;
        }
    }

    /** What the parser returns: the list in the system's order, and each one's instant. */
    static final class Tasks {
        final List<String> packages;
        final Map<String, Long> lastActiveAt;

        Tasks(@NonNull List<String> packages, @NonNull Map<String, Long> lastActiveAt) {
            this.packages = Collections.unmodifiableList(packages);
            this.lastActiveAt = Collections.unmodifiableMap(lastActiveAt);
        }
    }

    /**
     * The system tasks, with each one's instant. The instant is the dumpsys
     * `lastActiveTime`, and it is what tells the screen whether a dismissal still
     * holds: the task is the same before and after the app is reopened.
     */
    @NonNull
    static Tasks recentTasks(@Nullable String dumpsysOutput) {
        if (dumpsysOutput == null || dumpsysOutput.isEmpty()) {
            return new Tasks(Collections.emptyList(), Collections.emptyMap());
        }

        List<String> packages = new ArrayList<>();
        Map<String, Long> lastActiveAt = new HashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        String type = null;
        String packageName = null;
        long lastActive = 0L;
        // -1 = the dumpsys did not say. Becomes "do not discard" on flush.
        int activities = -1;
        boolean insideBlock = false;

        for (String line : dumpsysOutput.split("\n")) {
            String trimmed = line.trim();

            if (trimmed.startsWith(BLOCK_PREFIX)) {
                flush(seen, packages, lastActiveAt, type, packageName, lastActive,
                        activities);
                type = valueAfter(trimmed, TYPE_KEY);
                packageName = null;
                lastActive = 0L;
                activities = -1;
                // `sz=` sits at the end of the Recent #N line. It only counts on
                // this line: a detail line starting with sz does not describe the
                // task.
                String size = valueAfter(trimmed, SIZE_KEY);
                if (size != null) {
                    try {
                        activities = Integer.parseInt(trimBrace(size));
                    } catch (NumberFormatException ignored) {
                        // Unreadable value: the field exists but cannot be
                        // understood. Better to show the app than to hide it on a
                        // parse doubt.
                        activities = -1;
                    }
                }
                insideBlock = true;
                continue;
            }
            if (!insideBlock || trimmed.isEmpty()) {
                continue;
            }
            // Only the component line and the intent line matter, and the filter
            // is by content: the intent line starts with "i", and a
            // beginsWith("m") used to discard it before the fallback had a chance.
            if (trimmed.contains(LAST_ACTIVE_KEY)) {
                lastActive = parseMillis(valueAfter(trimmed, LAST_ACTIVE_KEY));
                continue;
            }

            boolean componentLine = trimmed.contains(COMPONENT_KEY);
            boolean intentLine = trimmed.startsWith("intent=");
            if (!componentLine && !intentLine) {
                continue;
            }

            String found = packageOf(valueAfter(trimmed, COMPONENT_KEY));
            if (found == null) {
                // The intent brings the same component in another notation. It
                // serves as a backup in case the block has no component line.
                found = packageOf(valueAfter(intentOf(line), COMPONENT_FALLBACK_KEY));
            }
            if (found != null) {
                packageName = found;
            }
        }
        flush(seen, packages, lastActiveAt, type, packageName, lastActive, activities);
        return new Tasks(packages, lastActiveAt);
    }

    /** The dumpsys writes `208466837 (inactive for 0s)`: only the number matters. */
    private static long parseMillis(@Nullable String raw) {
        if (raw == null) {
            return 0L;
        }
        int paren = raw.indexOf(' ');
        String digits = paren < 0 ? raw : raw.substring(0, paren);
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            // Unreadable instant: 0, which treats the dismissal as newer than the
            // task and keeps the app hidden. Erring toward hiding is better than
            // erring toward showing an app the person asked to remove.
            return 0L;
        }
    }

    /** Closes the current block, if it is an app. */
    private static void flush(@NonNull Set<String> seen,
                              @NonNull List<String> packages,
                              @NonNull Map<String, Long> lastActiveAt,
                              @Nullable String type,
                              @Nullable String packageName,
                              long lastActive,
                              int activities) {
        if (packageName == null
                || NON_APP_TASK_TYPES.contains(type)
                || OUR_PACKAGE.equals(packageName)
                // Ghost task: the dumpsys lists the closed app's task, but with
                // sz=0; without this line, closing, leaving and coming back
                // brought the app back. An absent `sz` discards nobody.
                || activities == 0
                || !seen.add(packageName)) {
            return;
        }
        packages.add(packageName);
        lastActiveAt.put(packageName, lastActive);
    }

    /**
     * Strips the brace that closes the line: `sz=0` glued on would become "0}",
     * which is not a number, and the ghost task would pass as if it were an open
     * app.
     */
    @NonNull
    private static String trimBrace(@NonNull String raw) {
        int end = raw.length();
        while (end > 0) {
            char c = raw.charAt(end - 1);
            if (c == '}' || c == ')' || c == ',') {
                end--;
                continue;
            }
            break;
        }
        return raw.substring(0, end);
    }

    /** The text between the braces of the `intent={...}` line, or null if there is none. */
    @Nullable
    private static String intentOf(@NonNull String line) {
        int open = line.indexOf("intent={");
        if (open < 0) {
            return null;
        }
        int close = line.indexOf('}', open);
        return close < 0 ? null : line.substring(open, close);
    }

    /**
     * The first value of `key` in the line, cut at the space. Tolerant of a null
     * line because the component fallback comes from a block without an intent
     * line.
     */
    @Nullable
    private static String valueAfter(@Nullable String line, @NonNull String key) {
        if (line == null) {
            return null;
        }
        int at = line.indexOf(key);
        if (at < 0) {
            return null;
        }
        int from = at + key.length();
        int to = line.indexOf(' ', from);
        return to < 0 ? line.substring(from) : line.substring(from, to);
    }

    /** `com.discord/.main.MainActivity` → `com.discord`. */
    @Nullable
    private static String packageOf(@Nullable String component) {
        if (component == null || component.isEmpty()) {
            return null;
        }
        int slash = component.indexOf('/');
        return slash < 0 ? component : component.substring(0, slash);
    }
}
