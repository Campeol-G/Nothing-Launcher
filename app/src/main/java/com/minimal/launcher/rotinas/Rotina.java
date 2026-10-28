package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * A time block: from the start, inclusive, to the end, exclusive, on the days it
 * names. A block whose end is before its start crosses midnight — that is the
 * common case (`23:00-07:00`), not an error. The start date, not the day being
 * consulted, is what identifies the occurrence.
 */
public final class Rotina {

    @NonNull
    public final Set<DayOfWeek> dias;
    /** Minutes since midnight; never {@link Minutos#DIA}, because a block cannot start at midnight's end. */
    public final int inicioMin;
    /** Minutes since midnight; {@link Minutos#DIA} means the block ends at midnight. */
    public final int fimMin;
    @NonNull
    public final String perfil;

    public Rotina(@NonNull Set<DayOfWeek> dias, int inicioMin, int fimMin,
                  @NonNull String perfil) {
        if (dias.isEmpty()) {
            throw new IllegalArgumentException("block without days");
        }
        if (inicioMin < 0 || inicioMin >= Minutos.DIA) {
            throw new IllegalArgumentException("start outside the day: " + inicioMin);
        }
        if (fimMin < 1 || fimMin > Minutos.DIA) {
            throw new IllegalArgumentException("end outside the day: " + fimMin);
        }
        if (inicioMin == fimMin) {
            throw new IllegalArgumentException("zero-length block");
        }
        if (perfil.trim().isEmpty()) {
            throw new IllegalArgumentException("block without a name");
        }
        this.dias = Collections.unmodifiableSet(EnumSet.copyOf(dias));
        this.inicioMin = inicioMin;
        this.fimMin = fimMin;
        this.perfil = perfil;
    }

    /**
     * The date that started the occurrence covering the instant, or null when
     * nothing is on. It can only be today or yesterday.
     */
    @Nullable
    public LocalDate inicioAtivoEm(@NonNull LocalDateTime instante) {
        LocalDate hoje = instante.toLocalDate();
        if (comecaEm(instante, hoje)) {
            return hoje;
        }
        if (comecaEm(instante, hoje.minusDays(1))) {
            return hoje.minusDays(1);
        }
        return null;
    }

    /**
     * Does this entry cover the instant? It can only have started today or
     * yesterday, so the check looks at both dates instead of walking the week.
     */
    public boolean ativaEm(@NonNull LocalDateTime instante) {
        return inicioAtivoEm(instante) != null;
    }

    private boolean comecaEm(@NonNull LocalDateTime instante, @NonNull LocalDate data) {
        if (!dias.contains(data.getDayOfWeek())) {
            return false;
        }
        return !instante.isBefore(inicioEm(data)) && instante.isBefore(fimEm(data));
    }

    @NonNull
    public LocalDateTime inicioEm(@NonNull LocalDate data) {
        return data.atStartOfDay().plusMinutes(inicioMin);
    }

    @NonNull
    public LocalDateTime fimEm(@NonNull LocalDate data) {
        LocalDateTime fim = data.atStartOfDay().plusMinutes(fimMin);
        return fimMin < inicioMin ? fim.plusDays(1) : fim;
    }

    /** Stable identity of one occurrence, including the date it started. */
    @NonNull
    public String chave(@NonNull LocalDate dataInicio) {
        return dataInicio + "|" + Dias.texto(dias) + "|"
                + Minutos.texto(inicioMin) + "-" + Minutos.texto(fimMin) + "|" + perfil;
    }

}
