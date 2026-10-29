package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;

/**
 * What a pause may be: at least 2 days, starting tomorrow or later, 45 days
 * at most, one at a time with 3 days after the previous one. Active pauses
 * extend up to 3 times (1–7 days each, same 45-day ceiling) and their routine
 * edits stop at 2. Null means the dates pass; anything else is the refusal
 * the screen shows.
 */
public final class PausaRegras {

    public static final int MINIMO_DIAS = 2;
    public static final int MAXIMO_DIAS = 45;
    public static final int MAXIMO_EXTENSOES = 3;
    public static final int EXTENSAO_MINIMA = 1;
    public static final int EXTENSAO_MAXIMA = 7;
    public static final int COOLDOWN_DIAS = 3;
    public static final int MAXIMO_EDICOES_ATIVA = 2;

    private PausaRegras() {
    }

    @Nullable
    public static String validarCriacao(@NonNull LocalDate inicio, @NonNull LocalDate fim,
                                        @NonNull LocalDate hoje,
                                        @Nullable LocalDate anteriorFim) {
        if (dias(inicio, fim) < MINIMO_DIAS) {
            return "Pause needs at least 2 days";
        }
        if (inicio.isBefore(hoje.plusDays(1))) {
            return "Pause starts tomorrow or later";
        }
        if (dias(inicio, fim) > MAXIMO_DIAS) {
            return "Pause is 45 days at most";
        }
        if (anteriorFim != null && inicio.isBefore(anteriorFim.plusDays(COOLDOWN_DIAS))) {
            return "Next pause starts 3 days after the previous one";
        }
        return null;
    }

    @Nullable
    public static String validarExtensao(@NonNull Pausa pausa, int dias) {
        if (dias < EXTENSAO_MINIMA || dias > EXTENSAO_MAXIMA) {
            return "Extension is 1 to 7 days";
        }
        if (pausa.extensoes >= MAXIMO_EXTENSOES) {
            return "Pause extends 3 times at most";
        }
        if (pausa.diasTotal() + dias > MAXIMO_DIAS) {
            return "Pause is 45 days at most";
        }
        return null;
    }

    public static boolean podeEditarAtiva(@NonNull Pausa pausa) {
        return pausa.edicoes < MAXIMO_EDICOES_ATIVA;
    }

    private static int dias(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        return (int) (fim.toEpochDay() - inicio.toEpochDay() + 1);
    }
}
