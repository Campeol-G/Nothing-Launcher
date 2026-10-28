package com.minimal.launcher.apps;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.rotinas.Modo;

/** Keeps the app list and the favorites consistent with what is installed. Registered
 *  by LauncherApp: without it, an uninstalled app would stay in favorites forever. */
public final class PackageChangeReceiver extends BroadcastReceiver {

    private static volatile PackageChangeReceiver instance;

    /** Filter with the events that really change the list. */
    public static IntentFilter filter() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        return filter;
    }

    @Nullable
    public static PackageChangeReceiver get() {
        return instance;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        instance = this;

        AppRepository repository = AppRepository.get(context);
        String action = intent.getAction();
        if (Intent.ACTION_PACKAGE_CHANGED.equals(action)) {
            // Only the label or the enabled activity changed: the cache still
            // holds, but the favorites are worth re-reading because an app may
            // have gone off the air.
            repository.invalidate();
            repository.preload();
            // An app that appeared or vanished mid-block changes what the block can
            // hide and what it must free: reconcile now, not at the next minute tick.
            Modo.invalidarCache();
            Modo.atualizar(context);
            pruneFavorites(context);
            return;
        }

        repository.invalidate();
        // Reloads in the background: whoever installed or uninstalled an app waits
        // until the next search, not until the next keypress.
        repository.preload();
        Modo.invalidarCache();
        Modo.atualizar(context);

        boolean removed = Intent.ACTION_PACKAGE_REMOVED.equals(action)
                && !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false);
        if (removed) {
            String packageName = intent.getData() != null
                    ? intent.getData().getSchemeSpecificPart()
                    : null;
            if (packageName != null) {
                new FavoritesStore(context).removePackage(packageName);
            }
        }
    }

    /** getFavorites() rewrites the stored list without the components that vanished. */
    private static void pruneFavorites(@NonNull Context context) {
        new FavoritesStore(context).getFavorites();
    }
}
