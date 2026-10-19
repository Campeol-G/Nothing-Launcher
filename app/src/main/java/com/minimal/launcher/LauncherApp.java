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
        // A cópia de segurança vem antes de tudo: preferências vazias são
        // devolvidas do espelho antes de o app decidir o que fazer com elas.
        boolean restaurou = PrefsBackup.restoreIfEmpty(this);
        PrefsBackup.watch(this);
        Log.iniciou(usuario(), PrefsBackup.resumo(this), restaurou);
        // Monta a lista de apps fora da main thread, para estar pronta antes da busca.
        AppRepository.get(this).preload();
        new FavoritesStore(this).ensureSeeded();
        registerPackageWatcher(this);
    }

    /** O número do usuário do aparelho: o uid do processo carrega o usuário nos
     *  primeiros dígitos, e cada perfil tem as suas preferências. */
    private static int usuario() {
        return android.os.Process.myUid() / 100000;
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