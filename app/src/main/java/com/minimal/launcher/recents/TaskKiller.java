package com.minimal.launcher.recents;

import androidx.annotation.NonNull;

import java.util.List;

/**
 * Killing apps. Just that — the X on the recents screen is what takes the app off
 * the list. Killing is the bonus and may not come: system apps do not die with
 * `force-stop`, and without Shizuku nothing is killed. None of that is a failure,
 * which is why the interface does not return success.
 */
public interface TaskKiller {

    /** Can it kill right now? It only decides; it does not hang this on the screen. */
    boolean isAvailable();

    /** Best effort: it fails silently, does not throw, and does not return success. */
    void kill(@NonNull String packageName);

    /** Best effort, like kill. */
    void killAll(@NonNull List<String> packageNames);
}
