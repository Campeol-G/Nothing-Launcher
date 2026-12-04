package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One entry bound to the date it started. The date is what makes a block that
 * crossed midnight still belong to yesterday, and what the skip key is built
 * from: the same routine tomorrow is another occurrence.
 */
public final class Ativa {

    @NonNull
    public final Rotina rotina;
    @NonNull
    public final LocalDate dataInicio;

    public Ativa(@NonNull Rotina rotina, @NonNull LocalDate dataInicio) {
        this.rotina = rotina;
        this.dataInicio = dataInicio;
    }

    @NonNull
    public String chave() {
        return rotina.chave(dataInicio);
    }

    @NonNull
    public LocalDateTime inicio() {
        return rotina.inicioEm(dataInicio);
    }

    @NonNull
    public LocalDateTime fim() {
        return rotina.fimEm(dataInicio);
    }
}
