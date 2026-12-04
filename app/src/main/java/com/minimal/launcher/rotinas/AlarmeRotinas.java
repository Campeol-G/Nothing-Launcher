package com.minimal.launcher.rotinas;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.Log;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Wakes the app at the next schedule boundary, so a block starts or ends with
 * the screen off and another app in front. The alarm is one-shot: every
 * reconciliation schedules the following boundary, and a missed minute is
 * corrected by the reconciliation that the alarm itself triggers.
 *
 * <p>The receiver also listens for boot, time changes and app updates. Those are
 * the moments when the stored schedule and the phone's clock can disagree.
 */
public final class AlarmeRotinas extends BroadcastReceiver {

    public static final String ACAO_FRONTEIRA = "com.minimal.launcher.rotinas.FRONTEIRA";

    /** Fixed: one pending alarm per app, replaced on every scheduling pass. */
    private static final int PEDIDO = 0x524f;

    /**
     * Schedules the next boundary, or cancels when there is nothing to wake up
     * for. Exact when the system allows it; inexact otherwise, enough to be
     * close but not to promise the minute.
     */
    public static void agendar(@NonNull Context context) {
        Context app = context.getApplicationContext();
        RotinasStore store = new RotinasStore(app);
        if (!store.ligadas()) {
            cancelar(app);
            return;
        }

        Long rascunhoEm = null;
        if (store.temRascunho() && !store.rascunhoFalhou()) {
            rascunhoEm = store.rascunhoEm();
        }

        LocalDateTime proxima = RotinaEngine.proximaFronteira(
                store.agendaAtiva(), LocalDateTime.now(), rascunhoEm, store.pausa(),
                store.ajustes());
        if (proxima == null) {
            cancelar(app);
            return;
        }

        AlarmManager alarmes = app.getSystemService(AlarmManager.class);
        if (alarmes == null) {
            return;
        }
        long quando = proxima.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        PendingIntent pendente = pendente(app, PendingIntent.FLAG_UPDATE_CURRENT);
        if (pendente == null) {
            return;
        }
        boolean exato = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmes.canScheduleExactAlarms();
        try {
            if (exato) {
                alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente);
            } else {
                alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente);
            }
        } catch (SecurityException semPermissao) {
            // The permission can be revoked between the check and the call.
            alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente);
        }
        Log.modo("próxima fronteira " + proxima + (exato ? " exata" : " inexata"));
    }

    /** Cancels the pending boundary, if any. */
    public static void cancelar(@NonNull Context context) {
        Context app = context.getApplicationContext();
        PendingIntent pendente = pendente(app, PendingIntent.FLAG_NO_CREATE);
        if (pendente == null) {
            return;
        }
        AlarmManager alarmes = app.getSystemService(AlarmManager.class);
        if (alarmes != null) {
            alarmes.cancel(pendente);
        }
        pendente.cancel();
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        Context app = context.getApplicationContext();
        PendingResult pendente = goAsync();
        Thread trabalho = new Thread(() -> {
            try {
                Modo.reconciliar(app);
            } catch (RuntimeException falhou) {
                Log.modo("receiver falhou: " + falhou);
            } finally {
                try {
                    agendar(app);
                } finally {
                    // Only after this does the system know the broadcast is done;
                    // without it a long alarm could be killed halfway.
                    pendente.finish();
                }
            }
        }, "rotinas-alarme");
        trabalho.setDaemon(true);
        trabalho.start();
    }

    @Nullable
    private static PendingIntent pendente(@NonNull Context context, int flags) {
        Intent intent = new Intent(context, AlarmeRotinas.class).setAction(ACAO_FRONTEIRA);
        return PendingIntent.getBroadcast(context, PEDIDO, intent,
                flags | PendingIntent.FLAG_IMMUTABLE);
    }
}
