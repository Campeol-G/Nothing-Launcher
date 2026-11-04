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
import java.util.Locale;
import java.util.Set;

/**
 * The single routine-change quota: four different days a week, twelve a
 * month, one shared pool for every friction edit (routine, day, swap,
 * replace-on-delete). A second edit on the same creation day is free — the
 * quota limits how often the person changes their mind, not how many dates
 * one change touches. Past the monthly pool, three extras per rolling 60-day
 * window are the final ceiling; they never accumulate and die on recharge.
 */
public final class CotaUnica {

    public static final int SEMANA = 4;
    public static final int MES = 12;
    public static final int EXTRAS_MAX = 3;
    public static final int EXTRAS_JANELA_DIAS = 60;

    private CotaUnica() {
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

    /** Extra uses with their rolling window, persisted beside the pool. */
    public static final class Extras {
        @Nullable
        private final LocalDate janelaInicio;
        @NonNull
        private final List<LocalDate> usos;

        private Extras(@Nullable LocalDate janelaInicio, @NonNull List<LocalDate> usos) {
            this.janelaInicio = janelaInicio;
            this.usos = usos;
        }

        @NonNull
        public static Extras vazios() {
            return new Extras(null, new ArrayList<>());
        }

        /** Uses still inside the rolling window at `hoje`. */
        public int usosNaJanela(@NonNull LocalDate hoje) {
            if (janelaInicio == null || !hoje.isBefore(janelaInicio.plusDays(EXTRAS_JANELA_DIAS))) {
                return 0;
            }
            int total = 0;
            for (LocalDate uso : usos) {
                if (!uso.isAfter(hoje) && !uso.isBefore(janelaInicio)) {
                    total++;
                }
            }
            return total;
        }

        @NonNull
        public String serializar() {
            StringBuilder texto = new StringBuilder();
            if (janelaInicio != null) {
                texto.append("I|").append(janelaInicio).append('\n');
            }
            for (LocalDate uso : usos) {
                texto.append("U|").append(uso).append('\n');
            }
            return texto.toString();
        }

        @NonNull
        public static Extras parse(@Nullable String texto) {
            LocalDate inicio = null;
            List<LocalDate> usos = new ArrayList<>();
            if (texto == null || texto.trim().isEmpty()) {
                return vazios();
            }
            for (String linha : texto.split("\n")) {
                String limpa = linha.trim();
                if (limpa.startsWith("I|")) {
                    try {
                        inicio = LocalDate.parse(limpa.substring(2).trim());
                    } catch (DateTimeParseException invalida) {
                        inicio = null;
                    }
                } else if (limpa.startsWith("U|")) {
                    try {
                        usos.add(LocalDate.parse(limpa.substring(2).trim()));
                    } catch (DateTimeParseException invalida) {
                        // A malformed use is dropped, not the whole record.
                    }
                }
            }
            if (inicio == null && !usos.isEmpty()) {
                inicio = usos.get(0);
            }
            return new Extras(inicio, usos);
        }
    }

    /** What a save wrote: the pool and the extras after it. */
    public static final class Resultado {
        @NonNull
        public final List<Registro> registros;
        @NonNull
        public final Extras extras;

        private Resultado(@NonNull List<Registro> registros, @NonNull Extras extras) {
            this.registros = registros;
            this.extras = extras;
        }
    }

    /** The pool alone decides, ignoring extras. */
    public static boolean podeEditarSemExtras(@NonNull List<Registro> registros,
                                              @NonNull LocalDate hoje) {
        if (jaEditadoHoje(registros, hoje)) {
            return true;
        }
        return usadosNaSemana(registros, hoje) < SEMANA
                && usadosNoMes(registros, hoje) < MES;
    }

    /**
     * The extras path alone: the weekly cap still rules even with extras free,
     * and an extra only exists past the monthly pool inside its window.
     */
    public static boolean podeEditarComExtras(@NonNull List<Registro> registros,
                                              @NonNull LocalDate hoje,
                                              @NonNull Extras extras) {
        if (jaEditadoHoje(registros, hoje)) {
            return true;
        }
        if (usadosNaSemana(registros, hoje) >= SEMANA) {
            return false;
        }
        return extras.usosNaJanela(hoje) < EXTRAS_MAX;
    }

    /** Pool first, extras past the monthly pool. Same-day re-edit is free. */
    public static boolean podeEditar(@NonNull List<Registro> registros,
                                     @NonNull LocalDate hoje,
                                     @NonNull Extras extras) {
        if (podeEditarSemExtras(registros, hoje)) {
            return true;
        }
        // The weekly cap rules even with extras free; extras only cover an
        // exhausted month while the week still has room.
        if (usadosNaSemana(registros, hoje) >= SEMANA) {
            return false;
        }
        return podeEditarComExtras(registros, hoje, extras);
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

    /**
     * Spends one extra. An expired window reopens at `hoje`; the caller gates
     * with {@link #podeEditar} first.
     */
    @NonNull
    public static Extras usarExtra(@NonNull Extras extras, @NonNull LocalDate hoje) {
        if (extras.janelaInicio == null
                || !hoje.isBefore(extras.janelaInicio.plusDays(EXTRAS_JANELA_DIAS))) {
            List<LocalDate> usos = new ArrayList<>();
            usos.add(hoje);
            return new Extras(hoje, usos);
        }
        List<LocalDate> usos = new ArrayList<>(extras.usos);
        usos.add(hoje);
        return new Extras(extras.janelaInicio, usos);
    }

    /**
     * One edit through the whole system: the pool when it allows (extras die
     * on recharge, never accumulate), otherwise one extra.
     */
    @NonNull
    public static Resultado registrarComExtras(@NonNull List<Registro> registros,
                                               @NonNull LocalDate hoje,
                                               long millis,
                                               @NonNull Extras extras) {
        if (podeEditarSemExtras(registros, hoje)) {
            return new Resultado(registrar(registros, hoje, millis), Extras.vazios());
        }
        if (usadosNaSemana(registros, hoje) < SEMANA) {
            return new Resultado(registrar(registros, hoje, millis), usarExtra(extras, hoje));
        }
        return new Resultado(registrar(registros, hoje, millis), extras);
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

    @NonNull
    public static LocalDate proximoResetSemana(@NonNull LocalDate hoje) {
        return hoje.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @NonNull
    public static LocalDate proximoResetMes(@NonNull LocalDate hoje) {
        return hoje.withDayOfMonth(1).plusMonths(1);
    }

    /** English quota message with the actionable reset date. */
    @NonNull
    public static String mensagemLimite(@NonNull List<Registro> registros,
                                        @NonNull LocalDate hoje) {
        boolean semanaCheia = usadosNaSemana(registros, hoje) >= SEMANA;
        boolean mesCheio = usadosNoMes(registros, hoje) >= MES;
        LocalDate proximo = null;
        if (semanaCheia) {
            proximo = proximoResetSemana(hoje);
        }
        if (mesCheio) {
            LocalDate resetMes = proximoResetMes(hoje);
            if (proximo == null || resetMes.isAfter(proximo)) {
                proximo = resetMes;
            }
        }
        if (proximo == null) {
            proximo = hoje;
        }
        return String.format(Locale.ROOT,
                "Routine edit limit reached (4 a week, 12 a month) — back on %02d/%02d",
                proximo.getDayOfMonth(), proximo.getMonthValue());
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
