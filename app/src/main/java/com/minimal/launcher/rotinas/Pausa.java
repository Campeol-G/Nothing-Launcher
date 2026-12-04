package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * A planned pause as data: the first and last day off, how many times it was
 * extended, and how many times the pause routine was edited while active.
 * Dates travel as ISO text (`yyyy-MM-dd`), the same way the skip key travels
 * as one string: readable in the prefs and sortable without parsing clocks.
 */
public final class Pausa {

    @Nullable
    public final LocalDate inicio;
    @Nullable
    public final LocalDate fim;
    public final int extensoes;
    public final int edicoes;

    private Pausa(@Nullable LocalDate inicio, @Nullable LocalDate fim,
                  int extensoes, int edicoes) {
        this.inicio = inicio;
        this.fim = fim;
        this.extensoes = Math.max(0, extensoes);
        this.edicoes = Math.max(0, edicoes);
    }

    /** No pause: empty and invalid texts all land here. */
    @NonNull
    public static Pausa nenhuma() {
        return new Pausa(null, null, 0, 0);
    }

    /** Reads the stored form; anything unparsable is no pause, not a crash. */
    @NonNull
    public static Pausa ler(@Nullable String inicioIso, @Nullable String fimIso,
                            int extensoes, int edicoes) {
        LocalDate inicio = data(inicioIso);
        LocalDate fim = data(fimIso);
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            return nenhuma();
        }
        return new Pausa(inicio, fim, extensoes, edicoes);
    }

    public boolean existe() {
        return inicio != null && fim != null;
    }

    /** A pause with one more routine edit spent. */
    @NonNull
    public Pausa comEdicao() {
        return new Pausa(inicio, fim, extensoes, edicoes + 1);
    }

    /** A pause extended to a new end, counting one extension. */
    @NonNull
    public Pausa estendida(@NonNull LocalDate novoFim) {
        return new Pausa(inicio, novoFim, extensoes + 1, edicoes);
    }

    /** A pause with the same counters on new dates (editing a future pause). */
    @NonNull
    public Pausa comDatas(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        return new Pausa(inicio, fim, extensoes, edicoes);
    }

    /** A brand-new pause: no extensions spent, no edits spent. */
    @NonNull
    public static Pausa nova(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        return new Pausa(inicio, fim, 0, 0);
    }

    /** Both ends count: a pause from Monday to Friday is five days off. */
    public boolean ativaEm(@NonNull LocalDate data) {
        return existe() && !data.isBefore(inicio) && !data.isAfter(fim);
    }

    /** A pause only ever starts tomorrow or later, never today. */
    public boolean futuraEm(@NonNull LocalDate hoje) {
        return existe() && inicio.isAfter(hoje);
    }

    public int diasTotal() {
        return existe() ? (int) (fim.toEpochDay() - inicio.toEpochDay() + 1) : 0;
    }

    @Nullable
    private static LocalDate data(@Nullable String iso) {
        if (iso == null || iso.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(iso.trim());
        } catch (DateTimeParseException invalida) {
            return null;
        }
    }
}
