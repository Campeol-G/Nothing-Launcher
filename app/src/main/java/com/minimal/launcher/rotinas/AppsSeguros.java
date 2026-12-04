package com.minimal.launcher.rotinas;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;

import com.minimal.launcher.apps.AppRepository;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The apps that must survive any block: the launcher itself, calling, Settings,
 * the alarm clock, Shizuku, the keyboard, System UI and the installer. Hiding the
 * dialer or the keyboard would leave the person unable to undo the block from
 * inside the phone.
 *
 * <p>Fixed manufacturer packages are only added when installed; a name that does
 * not exist would never match anything anyway, but keeping the set honest makes
 * the status screen easier to trust.
 */
public final class AppsSeguros {

    private static final String[] FIXOS = {
            "com.android.phone",
            "com.android.server.telecom",
            "com.samsung.android.incallui",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "moe.shizuku.privileged.api",
            "moe.shizuku.manager",
            "com.android.systemui",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
    };

    private AppsSeguros() {
    }

    @NonNull
    public static Set<String> pacotes(@NonNull Context context) {
        LinkedHashSet<String> seguros = new LinkedHashSet<>();
        seguros.add(context.getPackageName());

        AppRepository repositorio = AppRepository.get(context);
        adicionarComponente(seguros, repositorio.resolveDialerApp());
        adicionarComponente(seguros, repositorio.resolveSettingsApp());

        Intent alarme = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        ResolveInfo info = context.getPackageManager()
                .resolveActivity(alarme, PackageManager.MATCH_DEFAULT_ONLY);
        if (info != null && info.activityInfo != null) {
            seguros.add(info.activityInfo.packageName);
        }

        for (String pacote : FIXOS) {
            if (instalado(context, pacote)) {
                seguros.add(pacote);
            }
        }
        adicionarImes(context, seguros);

        return Collections.unmodifiableSet(seguros);
    }

    public static boolean seguro(@NonNull Context context, @NonNull String pacote) {
        return pacotes(context).contains(pacote);
    }

    private static void adicionarImes(@NonNull Context context,
                                      @NonNull Set<String> destino) {
        InputMethodManager imes =
                (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imes != null) {
            for (InputMethodInfo ime : imes.getEnabledInputMethodList()) {
                destino.add(ime.getPackageName());
            }
        }
        // The current one is normally in the enabled list, but a changed setting
        // during the block should not make the keyboard disappear.
        String atual = Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName componente = ComponentName.unflattenFromString(atual == null ? "" : atual);
        if (componente != null) {
            destino.add(componente.getPackageName());
        }
    }

    private static boolean instalado(@NonNull Context context, @NonNull String pacote) {
        try {
            context.getPackageManager().getPackageInfo(pacote, 0);
            return true;
        } catch (PackageManager.NameNotFoundException naoExiste) {
            return false;
        }
    }

    private static void adicionarComponente(@NonNull Set<String> destino,
                                            @androidx.annotation.Nullable String componente) {
        if (componente == null) {
            return;
        }
        int barra = componente.indexOf('/');
        String pacote = barra < 0 ? componente : componente.substring(0, barra);
        if (!pacote.isEmpty()) {
            destino.add(pacote);
        }
    }
}
