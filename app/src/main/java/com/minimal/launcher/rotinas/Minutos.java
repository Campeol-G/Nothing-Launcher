package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.time.LocalTime;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The minute of the day as one integer. Everything the schedule compares — the
 * start of a block, its end, midnight — is this number, so the edge cases live
 * in one place instead of being repeated in the engine.
 */
public final class Minutos {

    public static final int DIA = 24 * 60;

    private static final Pattern HORA = Pattern.compile("^(\\d{1,2}):(\\d{2})$");

    private Minutos() {
    }

    /**
     * The minutes since midnight, or {@code -1} when the text is not a clock
     * time. {@code 24:00} is accepted only as an end, because a block may end at
     * midnight but may not start there.
     */
    public static int deTexto(@NonNull String texto, boolean permite24) {
        Matcher m = HORA.matcher(texto.trim());
        if (!m.matches()) {
            return -1;
        }
        int hora = Integer.parseInt(m.group(1));
        int minuto = Integer.parseInt(m.group(2));
        if (minuto > 59) {
            return -1;
        }
        if (hora == 24 && permite24 && minuto == 0) {
            return DIA;
        }
        if (hora > 23) {
            return -1;
        }
        return hora * 60 + minuto;
    }

    @NonNull
    public static String texto(int minutos) {
        if (minutos == DIA) {
            return "24:00";
        }
        return String.format(Locale.ROOT, "%02d:%02d", minutos / 60, minutos % 60);
    }

    @NonNull
    public static String texto(@NonNull LocalTime hora) {
        return texto(hora.getHour() * 60 + hora.getMinute());
    }
}
