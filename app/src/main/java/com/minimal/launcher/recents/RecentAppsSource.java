package com.minimal.launcher.recents;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/**
 * The apps open right now, coming from the system.
 *
 * There is no public API to read the task list, so the read goes through
 * Shizuku, which runs `dumpsys activity recents` with the shell identity. Without
 * Shizuku the screen says there is nothing to show, instead of faking an empty
 * list.
 */
public final class RecentAppsSource {

    /** What the screen gets back, always on the main thread. */
    public interface Callback {
        /**
         * @param entries apps in usage order, most recent first.
         * @param shizukuMissing true when the task list could not be read.
         *                "Empty" and "could not tell" are different things.
         */
        void onLoaded(@NonNull List<AppEntry> entries, boolean shizukuMissing);
    }

    /** Reads the output of `dumpsys activity recents`. Exists to allow testing. */
    public interface TaskLister {
        /** @return the command's raw output, or null if it could not be read. */
        String readTasks();
    }

    private RecentAppsSource() {
    }

    /**
     * Last known result. The recents preview is born before the new read
     * finishes; without this it would come in empty and the list would show up
     * after the screen swap.
     *
     * Writes always happen on the main thread (the loadAsync callback), so no
     * synchronization is needed.
     */
    @NonNull
    private static List<AppEntry> cachedEntries = Collections.emptyList();
    private static boolean cachedShizukuMissing;
    private static boolean cachedLoaded;

    /** Copy of the last list; never returns the internal list. */
    @NonNull
    public static List<AppEntry> cachedEntries() {
        return new ArrayList<>(cachedEntries);
    }

    /** true when the last read failed for lack of Shizuku. */
    public static boolean cachedShizukuMissing() {
        return cachedLoaded && cachedShizukuMissing;
    }

    public static void removeFromCache(@NonNull String packageName) {
        List<AppEntry> next = new ArrayList<>(cachedEntries.size());
        for (AppEntry entry : cachedEntries) {
            if (!entry.packageName.equals(packageName)) {
                next.add(entry);
            }
        }
        cachedEntries = next;
    }

    public static void clearCache() {
        cachedEntries = Collections.emptyList();
    }

    public static void loadAsync(@NonNull Context context, @NonNull Callback callback) {
        Context appContext = context.getApplicationContext();
        // The preview and the real screen show the same list from the first
        // frame; the new read arrives later and updates both.
        if (cachedLoaded) {
            callback.onLoaded(cachedEntries(), cachedShizukuMissing);
        }
        // The result crosses from one to the other through the holder, because
        // the signature carries no data from one Runnable to the other.
        final Result[] holder = new Result[1];
        AppRepository.get(appContext).executeAsync(
                () -> holder[0] = read(appContext),
                () -> {
                    Result result = holder[0];
                    if (result == null) {
                        // The queue failed before read() returned: without this
                        // the screen would be left with no list and no
                        // explanation at all.
                        cachedEntries = Collections.emptyList();
                        cachedShizukuMissing = true;
                        cachedLoaded = true;
                        callback.onLoaded(Collections.emptyList(), true);
                        return;
                    }
                    cachedEntries = new ArrayList<>(result.entries);
                    cachedShizukuMissing = result.shizukuMissing;
                    cachedLoaded = true;
                    callback.onLoaded(result.entries, result.shizukuMissing);
                });
    }

    private static final class Result {
        final List<AppEntry> entries;
        final boolean shizukuMissing;

        Result(List<AppEntry> entries, boolean shizukuMissing) {
            this.entries = entries;
            this.shizukuMissing = shizukuMissing;
        }
    }

    /**
     * Reads, parses and cross-references. All on the queue: it was on the main
     * thread that search froze on the first keypress.
     */
    @NonNull
    private static Result read(@NonNull Context context) {
        String output;
        try {
            output = new ShizukuTaskLister().readTasks();
        } catch (RuntimeException e) {
            // Dead binder, Shizuku stopped, ROM without the command: expected state.
            return new Result(Collections.emptyList(), true);
        }
        if (output == null) {
            return new Result(Collections.emptyList(), true);
        }
        return new Result(crossWithInstalledApps(context, output), false);
    }

    /**
     * Task packages → real apps, with the Android label: the `dumpsys` returns
     * the package, and without this cross-reference the row would have no name and
     * no component to open.
     */
    @NonNull
    private static List<AppEntry> crossWithInstalledApps(@NonNull Context context,
                                                         @NonNull String dumpsysOutput) {
        TaskListParser.Tasks tasks = TaskListParser.recentTasks(dumpsysOutput);
        List<String> packages = RecentRanker.apply(
                tasks.packages,
                new DismissedStore(context).snapshot(),
                tasks.lastActiveAt);

        HashMap<String, AppEntry> byPackage = new HashMap<>();
        for (AppEntry installed : AppRepository.get(context).getAllApps()) {
            // putIfAbsent: the app list comes sorted by label, package and
            // component, and "last wins" would leave the component with the
            // larger name.
            byPackage.putIfAbsent(installed.packageName, installed);
        }

        List<AppEntry> result = new ArrayList<>(packages.size());
        for (String packageName : packages) {
            AppEntry installed = byPackage.get(packageName);
            if (installed != null) {
                result.add(installed);
            }
        }
        return result;
    }
}
