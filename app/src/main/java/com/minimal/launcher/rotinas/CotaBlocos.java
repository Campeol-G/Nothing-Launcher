package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The block edit quota: three different blocks a week, nine a month. Editing the
 * same block twice in one day is one edit, not two — the point is to make the
 * person think before changing behavior, not to punish a correction.
 */
public final class CotaBlocos {

    public static final int SEMANA = 3;
    public static final int MES = 9;

    private CotaBlocos() {
    }

    public static final class Registro {
        @NonNull
        public final String bloco;
        @NonNull
        public final LocalDate data;
        public final long millis;

        public Registro(@NonNull String bloco, @NonNull LocalDate data, long millis) {
            this.bloco = bloco;
            this.data = data;
            this.millis = millis;
        }
    }

    public static boolean podeEditar(@NonNull List<Registro> registros, @NonNull String bloco,
                                     @NonNull LocalDate hoje) {
        if (jaEditadoHoje(registros, bloco, hoje)) {
            return true;
        }
        return usadosNaSemana(registros, hoje) < SEMANA
                && usadosNoMes(registros, hoje) < MES;
    }

    @NonNull
    public static List<Registro> registrar(@NonNull List<Registro> registros,
                                           @NonNull String bloco, @NonNull LocalDate hoje,
                                           long millis) {
        List<Registro> novos = new ArrayList<>(registros);
        if (!jaEditadoHoje(registros, bloco, hoje)) {
            novos.add(new Registro(bloco, hoje, millis));
        }
        return novos;
    }

    public static int usadosNaSemana(@NonNull List<Registro> registros,
                                     @NonNull LocalDate hoje) {
        LocalDate inicio = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate fim = inicio.plusDays(6);
        return contar(registros, inicio, fim);
    }

    public static int usadosNoMes(@NonNull List<Registro> registros, @NonNull LocalDate hoje) {
        LocalDate inicio = hoje.withDayOfMonth(1);
        LocalDate fim = inicio.plusMonths(1).minusDays(1);
        return contar(registros, inicio, fim);
    }

    private static int contar(@NonNull List<Registro> registros,
                              @NonNull LocalDate inicio, @NonNull LocalDate fim) {
        Set<String> unicos = new HashSet<>();
        for (Registro registro : registros) {
            if (registro.data.isBefore(inicio) || registro.data.isAfter(fim)) {
                continue;
            }
            unicos.add(registro.bloco + "\u0000" + registro.data);
        }
        return unicos.size();
    }

    private static boolean jaEditadoHoje(@NonNull List<Registro> registros,
                                         @NonNull String bloco, @NonNull LocalDate hoje) {
        for (Registro registro : registros) {
            if (registro.bloco.equals(bloco) && registro.data.equals(hoje)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public static LocalDate proximoResetSemana(@NonNull LocalDate hoje) {
        return hoje.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @NonNull
    public static LocalDate proximoResetMes(@NonNull LocalDate hoje) {
        return hoje.withDayOfMonth(1).plusMonths(1);
    }

    @NonNull
    public static String serializar(@NonNull List<Registro> registros) {
        StringBuilder texto = new StringBuilder();
        for (Registro registro : registros) {
            texto.append(registro.bloco).append('|')
                    .append(registro.data).append('|')
                    .append(registro.millis).append('\n');
        }
        return texto.toString();
    }

    @NonNull
    public static List<Registro> parse(@Nullable String texto) {
        List<Registro> registros = new ArrayList<>();
        if (texto == null || texto.trim().isEmpty()) {
            return registros;
        }
        for (String linha : texto.split("\n")) {
            Registro registro = ler(linha);
            if (registro != null) {
                registros.add(registro);
            }
        }
        return registros;
    }

    @Nullable
    private static Registro ler(@NonNull String linha) {
        int ultimo = linha.lastIndexOf('|');
        if (ultimo < 0) {
            return null;
        }
        int penultimo = linha.lastIndexOf('|', ultimo - 1);
        if (penultimo <= 0) {
            return null;
        }
        String bloco = linha.substring(0, penultimo);
        try {
            LocalDate data = LocalDate.parse(linha.substring(penultimo + 1, ultimo));
            long millis = Long.parseLong(linha.substring(ultimo + 1).trim());
            return new Registro(bloco, data, millis);
        } catch (DateTimeParseException | NumberFormatException erro) {
            return null;
        }
    }
}
