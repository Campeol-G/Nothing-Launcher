package com.minimal.launcher.rotinas;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.R;

/**
 * The two routine notifications: a draft became the schedule, or it could not.
 * They are low importance and silent — the schedule already did its work; the
 * notification is the record, not an alarm.
 */
public final class Notificacoes {

    private static final String CANAL = "rotinas";
    private static final int ID_APLICADO = 1;
    private static final int ID_FALHOU = 2;

    private Notificacoes() {
    }

    /** Idempotent: the app creates it at start and every poster calls it again. */
    public static void criarCanal(@NonNull Context context) {
        NotificationManager manager = manager(context);
        if (manager == null) {
            return;
        }
        NotificationChannel canal = new NotificationChannel(CANAL,
                context.getString(R.string.notificacao_canal_rotinas),
                NotificationManager.IMPORTANCE_LOW);
        manager.createNotificationChannel(canal);
    }

    public static void aplicado(@NonNull Context context, @NonNull String vigencia) {
        mostrar(context, ID_APLICADO,
                context.getString(R.string.notificacao_aplicado_titulo),
                context.getString(R.string.notificacao_aplicado_texto, vigencia));
    }

    public static void falhou(@NonNull Context context) {
        mostrar(context, ID_FALHOU,
                context.getString(R.string.notificacao_falhou_titulo),
                context.getString(R.string.notificacao_falhou_texto));
    }

    /**
     * Without the notification permission the post is a no-op: the home warning
     * still tells the person, and a failed post must not break the promotion.
     */
    private static void mostrar(@NonNull Context context, int id,
                                @NonNull String titulo, @NonNull String texto) {
        NotificationManager manager = manager(context);
        if (manager == null || !manager.areNotificationsEnabled()) {
            return;
        }
        criarCanal(context);
        PendingIntent abrir = PendingIntent.getActivity(context, 0,
                new Intent(context, RotinasActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notificacao = new Notification.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_rotinas)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setStyle(new Notification.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .build();
        manager.notify(id, notificacao);
    }

    @Nullable
    private static NotificationManager manager(@NonNull Context context) {
        return context.getApplicationContext().getSystemService(NotificationManager.class);
    }
}
