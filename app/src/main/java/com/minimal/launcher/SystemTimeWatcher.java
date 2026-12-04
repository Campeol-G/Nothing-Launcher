package com.minimal.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * Keeps clock and date current without a timer of its own: ACTION_TIME_TICK
 * arrives once a minute, and the other events cover 12h/24h switches, time zone
 * and date changes while the main screen is open.
 */
public final class SystemTimeWatcher {

    public interface Listener {
        void onSystemTimeChanged();
    }

    private final Context appContext;
    private final Listener listener;
    private final BroadcastReceiver receiver;
    @Nullable
    private IntentFilter filter;

    public SystemTimeWatcher(@NonNull Context context, @NonNull Listener listener) {
        this.appContext = context.getApplicationContext();
        this.listener = listener;
        this.receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                SystemTimeWatcher.this.listener.onSystemTimeChanged();
            }
        };
    }

    public void start() {
        if (filter != null) {
            return;
        }
        filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        // ACTION_TIME_TICK comes from the system: without RECEIVER_EXPORTED it does not arrive on Android 13+.
        ContextCompat.registerReceiver(appContext, receiver, filter,
                ContextCompat.RECEIVER_EXPORTED);
    }

    public void stop() {
        if (filter == null) {
            return;
        }
        try {
            appContext.unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // Already unregistered: nothing to do.
        }
        filter = null;
    }
}
