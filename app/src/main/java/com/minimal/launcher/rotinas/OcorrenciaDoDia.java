package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.time.LocalDate;

/**
 * One entry as it appears on a calendar day: a block that started yesterday is
 * clipped to 00:00, and one that crosses midnight is clipped to 24:00. The
 * schedule keeps a single block; only the day view splits it.
 */
public final class OcorrenciaDoDia {

    @NonNull
    public final Rotina rotina;
    @NonNull
    public final LocalDate dataInicio;
    /** Minutes since midnight of the viewed day, 0 to 1440. */
    public final int inicioMin;
    public final int fimMin;
    public final boolean veioDeOntem;
    public final boolean continuaAmanha;

    OcorrenciaDoDia(@NonNull Rotina rotina, @NonNull LocalDate dataInicio,
                    int inicioMin, int fimMin,
                    boolean veioDeOntem, boolean continuaAmanha) {
        this.rotina = rotina;
        this.dataInicio = dataInicio;
        this.inicioMin = inicioMin;
        this.fimMin = fimMin;
        this.veioDeOntem = veioDeOntem;
        this.continuaAmanha = continuaAmanha;
    }

    @NonNull
    public String texto() {
        return Minutos.texto(inicioMin) + "–" + Minutos.texto(fimMin) + " " + rotina.perfil;
    }
}
