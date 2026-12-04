package com.minimal.launcher.rotinas;

import android.app.TimePickerDialog;
import android.content.Context;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;

import com.minimal.launcher.ClockFormatter;
import com.minimal.launcher.R;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Consumer;

/**
 * What the routines screen and the setup assistant show in common: the clock
 * of a line, the quota they read and the date they write.
 *
 * <p>One place, so the two screens cannot drift apart. The clock in particular
 * carries the midnight rule — the one edge case of the day — and it is the same
 * rule in both.
 */
public final class RotinasUi {

    private RotinasUi() {
    }

    /**
     * The clock of one end of a line. The picker opens where the line stands,
     * and the minutes it hands back are the ones the format writes: an end at
     * 23:59 — or at 00:00 — is the end of the day.
     */
    public static void pedirHora(@NonNull Context context, int atual, boolean inicio,
                                 @NonNull Consumer<Integer> aoEscolher) {
        TimePickerDialog dialogo = new TimePickerDialog(context,
                (v, hora, minuto) -> aoEscolher.accept(
                        Minutos.minutosConfirmados(hora, minuto, !inicio)),
                Minutos.horaDoRelogio(atual), Minutos.minutoDoRelogio(atual),
                DateFormat.is24HourFormat(context));
        dialogo.show();
    }

    /**
     * The two quota lines, the way the screens show them: the blocks and the
     * routine changes, each with the day the count opens again.
     */
    @NonNull
    public static String textoCota(@NonNull Context context, @NonNull RotinasStore store) {
        LocalDate hoje = LocalDate.now();
        List<CotaBlocos.Registro> blocos = store.cotaBlocos();
        LocalDate resetBlocos = primeiro(CotaBlocos.proximoResetSemana(hoje),
                CotaBlocos.proximoResetMes(hoje));
        String linhaBlocos = context.getString(R.string.rotinas_cota,
                CotaBlocos.usadosNaSemana(blocos, hoje), CotaBlocos.SEMANA,
                CotaBlocos.usadosNoMes(blocos, hoje), CotaBlocos.MES,
                data(context, resetBlocos));
        List<CotaRotinas.Registro> rotinas = store.cotaRotinas();
        LocalDate resetRotinas = primeiro(CotaRotinas.proximoResetSemana(hoje),
                CotaRotinas.proximoResetMes(hoje));
        return linhaBlocos + "\n" + context.getString(R.string.rotinas_cota_rotinas,
                CotaRotinas.usadosNaSemana(rotinas, hoje), CotaRotinas.SEMANA,
                CotaRotinas.usadosNoMes(rotinas, hoje), CotaRotinas.MES,
                data(context, resetRotinas));
    }

    /** The date the way the screens write it. */
    @NonNull
    public static String data(@NonNull Context context, @NonNull LocalDate dia) {
        return ClockFormatter.dateNumeric(context,
                dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }

    /** The earlier of two dates: the count opens again at the first of them. */
    @NonNull
    private static LocalDate primeiro(@NonNull LocalDate a, @NonNull LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
