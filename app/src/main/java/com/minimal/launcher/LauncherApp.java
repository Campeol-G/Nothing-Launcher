package com.minimal.launcher;

import android.app.Application;
import android.content.Context;
import android.content.IntentFilter;

import androidx.core.content.ContextCompat;

import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.apps.FavoritesStore;
import com.minimal.launcher.apps.PackageChangeReceiver;
import com.minimal.launcher.rotinas.Modo;
import com.minimal.launcher.rotinas.Notificacoes;

import rikka.shizuku.Shizuku;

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
        Notificacoes.criarCanal(this);
        Log.started(userId(), PrefsBackup.summary(this), restored);
        // Builds the app list off the main thread, so it is ready before search.
        AppRepository.get(this).preload();
        new FavoritesStore(this).ensureSeeded();
        registerPackageWatcher(this);
        ouvirShizuku();
        reconciliarModo();
    }

    /**
     * Applies the routine of this instant right away, on the same background
     * queue that is building the app list.
     *
     * This is what makes a block survive a reboot: the launcher is the home app,
     * so it starts with the phone, and whatever was applied before — including a
     * phone that was left silent — is reconciled here instead of waiting for the
     * first minute tick.
     */
    private void reconciliarModo() {
        AppRepository.get(this).executeAsync(() -> Modo.atualizar(this), () -> {
        });
    }

    /**
     * Shizuku may come up — or die — while the app is running. Either event
     * changes what can be enforced, so the block is reconciled again instead of
     * waiting for the next minute.
     */
    private void ouvirShizuku() {
        try {
            Shizuku.addBinderReceivedListenerSticky(() -> {
                Modo.invalidarCache();
                Modo.atualizar(this);
            });
            Shizuku.addBinderDeadListener(() -> {
                Modo.invalidarCache();
                Modo.atualizar(this);
            });
        } catch (RuntimeException semShizuku) {
            // Shizuku not installed: the rest of the mode still works.
        }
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
