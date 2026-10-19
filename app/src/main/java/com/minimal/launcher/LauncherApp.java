package com.minimal.launcher;

import android.app.Application;
import android.content.Context;
import android.content.IntentFilter;

import androidx.core.content.ContextCompat;

import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.apps.FavoritesStore;
import com.minimal.launcher.apps.PackageChangeReceiver;

/** Inicialização única: cache de apps, favoritos da primeira execução e o único
 *  receptor de broadcasts de pacote do processo. */
public final class LauncherApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Monta a lista de apps fora da main thread, para estar pronta antes da busca.
        AppRepository.get(this).preload();
        new FavoritesStore(this).ensureSeeded();
        registerPackageWatcher(this);
    }

    /** Sem ele, um app desinstalado ficaria nos favoritos para sempre. Registrado
     *  aqui, e não por activity, para não depender da tela que está aberta. */
    private static void registerPackageWatcher(Context context) {
        // Broadcasts do sistema precisam de RECEIVER_EXPORTED no Android 13+.
        ContextCompat.registerReceiver(
                context,
                new PackageChangeReceiver(),
                PackageChangeReceiver.filter(),
                ContextCompat.RECEIVER_EXPORTED);
    }
}