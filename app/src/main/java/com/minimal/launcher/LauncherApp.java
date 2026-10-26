package com.minimal.launcher;

import android.app.Application;
import android.content.Context;
import android.content.IntentFilter;

import androidx.core.content.ContextCompat;

import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.apps.FavoritesStore;
import com.minimal.launcher.apps.PackageChangeReceiver;

/** One-time initialization: app cache, first-run favorites and the process's
 *  single package broadcast receiver. */
public final class LauncherApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // The backup comes first: empty preferences are handed back from the
        // mirror before the app decides what to do with them.
        boolean restored = PrefsBackup.restoreIfEmpty(this);
        PrefsBackup.watch(this);
        Log.started(userId(), PrefsBackup.summary(this), restored);
        // Builds the app list off the main thread, so it is ready before search.
        AppRepository.get(this).preload();
        new FavoritesStore(this).ensureSeeded();
        registerPackageWatcher(this);
    }

    /** The device user number: the process uid carries the user in its first
     *  digits, and each profile has its own preferences. */
    private static int userId() {
        return android.os.Process.myUid() / 100000;
    }

    /** Without it, an uninstalled app would stay in favorites forever. Registered
     *  here, not per activity, so it does not depend on which screen is open. */
    private static void registerPackageWatcher(Context context) {
        // System broadcasts need RECEIVER_EXPORTED on Android 13+.
        ContextCompat.registerReceiver(
                context,
                new PackageChangeReceiver(),
                PackageChangeReceiver.filter(),
                ContextCompat.RECEIVER_EXPORTED);
    }
}
