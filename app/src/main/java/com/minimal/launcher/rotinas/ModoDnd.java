package com.minimal.launcher.rotinas;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.Log;

/**
 * Do Not Disturb, through the official API. It needs one access granted by hand
 * in the system settings ("Do not disturb access"), and it is worth the one
 * toggle: unlike a shell command, it survives a reboot, it can read what the
 * phone had before, and it puts it back.
 */
public final class ModoDnd {

    /** The interruption filters this app knows how to ask for. */
    public static final int NENHUM = NotificationManager.INTERRUPTION_FILTER_NONE;
    public static final int ALARMES = NotificationManager.INTERRUPTION_FILTER_ALARMS;
    public static final int PRIORIDADE = NotificationManager.INTERRUPTION_FILTER_PRIORITY;

    private ModoDnd() {
    }

    /** Is the access granted? Without it, nothing here talks to the system. */
    public static boolean concedido(@NonNull Context context) {
        NotificationManager manager = manager(context);
        try {
            return manager != null && manager.isNotificationPolicyAccessGranted();
        } catch (RuntimeException semServico) {
            return false;
        }
    }

    /** The screen where the person grants it. */
    public static void pedirAcesso(@NonNull Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException semTela) {
            // ROM without the screen: the settings row already says what to do.
        }
    }

    /** The filter in place right now, or zero when it cannot be read. */
    public static int atual(@NonNull Context context) {
        if (!concedido(context)) {
            return 0;
        }
        try {
            return manager(context).getCurrentInterruptionFilter();
        } catch (RuntimeException naoDeu) {
            return 0;
        }
    }

    /** Zero when the level asks for no change at all. */
    public static int filtroDe(@NonNull NivelDnd nivel) {
        switch (nivel) {
            case NADA:
                return NENHUM;
            case ALARMES:
                return ALARMES;
            case PRIORIDADE:
                return PRIORIDADE;
            default:
                return 0;
        }
    }

    /**
     * The one call that changes the phone. False means nothing changed: no
     * access, or a system that refused. The caller must not record success.
     */
    public static boolean aplicarFiltro(@NonNull Context context, int filtro) {
        if (!concedido(context)) {
            Log.modo("sem acesso a Não Perturbe: filtro " + filtro + " não aplicado");
            return false;
        }
        try {
            manager(context).setInterruptionFilter(filtro);
            return true;
        } catch (RuntimeException naoDeu) {
            Log.modo("o sistema recusou o filtro " + filtro + ": " + naoDeu);
            // No access, or a ROM that refuses: the block keeps hiding and killing,
            // it just does not silence.
            return false;
        }
    }

    @Nullable
    private static NotificationManager manager(@NonNull Context context) {
        return context.getApplicationContext().getSystemService(NotificationManager.class);
    }
}
