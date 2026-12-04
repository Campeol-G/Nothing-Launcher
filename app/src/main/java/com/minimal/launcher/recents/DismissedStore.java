package com.minimal.launcher.recents;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.Prefs;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which apps the person asked to take off the screen, and when.
 *
 * The task does not change when the app is reopened, so the dismissal instant is
 * the only way to tell "the task predates X" from "the person reopened it
 * afterwards".
 */
public final class DismissedStore {

    private static final String KEY_DISMISSED = "dismissed_apps";
    private static final String SEPARATOR = "\n";

    private static final String FIELD_SEPARATOR = "=";

    private final SharedPreferences prefs;
    /** Package → dismissal instant. The instant is what brings the app back. */
    private final Map<String, Long> dismissed = new LinkedHashMap<>();

    public DismissedStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE);
        this.dismissed.putAll(parse(prefs.getString(KEY_DISMISSED, null)));
    }

    /** Copy of the current state, so the caller can iterate freely. */
    @NonNull
    public Map<String, Long> snapshot() {
        return new LinkedHashMap<>(dismissed);
    }

    public void dismiss(@NonNull String packageName, long atMillis) {
        dismissed.put(packageName, atMillis);
        persist();
    }

    /** Forgets everything: "clear all" and the dismissed app's counter-flow. */
    public void clear() {
        if (dismissed.isEmpty()) {
            return;
        }
        dismissed.clear();
        persist();
    }

    private void persist() {
        StringBuilder joined = new StringBuilder();
        for (Map.Entry<String, Long> entry : dismissed.entrySet()) {
            if (joined.length() > 0) {
                joined.append(SEPARATOR);
            }
            joined.append(entry.getKey()).append(FIELD_SEPARATOR).append(entry.getValue());
        }
        prefs.edit().putString(KEY_DISMISSED, joined.toString()).apply();
    }

    /**
     * Malformed entries are ignored: the value comes from a file the user may have
     * edited, or from an earlier version of the app.
     */
    @NonNull
    private static Map<String, Long> parse(@Nullable String joined) {
        Map<String, Long> result = new LinkedHashMap<>();
        if (joined == null || joined.isEmpty()) {
            return result;
        }
        for (String line : joined.split(SEPARATOR, -1)) {
            int split = line.lastIndexOf(FIELD_SEPARATOR);
            if (split <= 0 || split == line.length() - 1) {
                continue;
            }
            try {
                result.put(line.substring(0, split),
                        Long.parseLong(line.substring(split + 1)));
            } catch (NumberFormatException ignored) {
                // Unreadable line: the dismissal is lost and the app shows up again.
            }
        }
        return result;
    }
}
