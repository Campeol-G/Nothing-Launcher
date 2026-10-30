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
 * The routine edit quota: two different days a week, six a month. A second
 * edit on the same creation day is free — the quota limits how often the
 * person changes their mind, not how many target dates one change touches.
 */
public final class CotaRotinas {

    public static final int SEMANA = 2;
    public static final int MES = 6;

    private CotaRotinas() {
    }

    public static final class Registro {
        @NonNull
        public final LocalDate data;
        public final long millis;

        public Registro(@NonNull LocalDate data, long millis) {
            this.data = data;
            this.millis = millis;
        }
    }

    public static boolean podeEditar(@NonNull List<Registro> registros,
                                     @NonNull LocalDate hoje) {
        if (jaEditadoHoje(registros, hoje)) {
            return true;
        }
        return usadosNaSemana(registros, hoje) < SEMANA
                && usadosNoMes(registros, hoje) < MES;
    }

    /** History-string shortcut for {@link #podeEditar(List, LocalDate)}. */
    public static boolean podeEditar(@Nullable String historico,
                                     @NonNull LocalDate hoje) {
        return podeEditar(parse(historico), hoje);
    }

    @NonNull
    public static List<Registro> registrar(@NonNull List<Registro> registros,
                                           @NonNull LocalDate hoje,
                                           long millis) {
        List<Registro> novos = new ArrayList<>(registros);
        if (!jaEditadoHoje(registros, hoje)) {
            novos.add(new Registro(hoje, millis));
        }
        return novos;
    }

    /** History-string shortcut for {@link #registrar(List, LocalDate, long)}. */
    @NonNull
    public static String registrar(@Nullable String historico,
                                   @NonNull LocalDate hoje,
                                   long millis) {
        return serializar(registrar(parse(historico), hoje, millis));
    }

    public static int usadosNaSemana(@NonNull List<Registro> registros,
                                     @NonNull LocalDate hoje) {
        LocalDate inicio = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate fim = inicio.plusDays(6);
        return contar(registros, inicio, fim);
    }

    public static int usadosNoMes(@NonNull List<Registro> registros,
                                  @NonNull LocalDate hoje) {
        LocalDate inicio = hoje.withDayOfMonth(1);
        LocalDate fim = inicio.plusMonths(1).minusDays(1);
        return contar(registros, inicio, fim);
    }

    private static int contar(@NonNull List<Registro> registros,
                              @NonNull LocalDate inicio, @NonNull LocalDate fim) {
        Set<LocalDate> unicos = new HashSet<>();
        for (Registro registro : registros) {
            if (registro.data.isBefore(inicio) || registro.data.isAfter(fim)) {
                continue;
            }
            unicos.add(registro.data);
        }
        return unicos.size();
    }

    private static boolean jaEditadoHoje(@NonNull List<Registro> registros,
                                         @NonNull LocalDate hoje) {
        for (Registro registro : registros) {
            if (registro.data.equals(hoje)) {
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
            texto.append(registro.data).append('|')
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
        int barra = linha.lastIndexOf('|');
        if (barra <= 0) {
            return null;
        }
        try {
            LocalDate data = LocalDate.parse(linha.substring(0, barra).trim());
            long millis = Long.parseLong(linha.substring(barra + 1).trim());
            return new Registro(data, millis);
        } catch (DateTimeParseException | NumberFormatException erro) {
            return null;
        }
    }
}
