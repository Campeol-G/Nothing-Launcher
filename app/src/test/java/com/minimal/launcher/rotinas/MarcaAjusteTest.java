package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import java.util.Collections;

import org.junit.Test;

/** The home line says where today's routine comes from. */
public class MarcaAjusteTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 30);

    private static Ajustes.Entrada entrada() {
        return new Ajustes.Entrada(Dias.deTexto("seg"),
                Minutos.deTexto("08:00", false), Minutos.deTexto("12:00", true),
                "estudo", "ALARMES||");
    }

    @Test public void semAjusteNaoMarca() {
        assertEquals("", Modo.marcaAjuste(true, Pausa.nenhuma(), Ajustes.vazio(), HOJE));
    }

    @Test public void desligadasNaoMarca() {
        Ajustes com = Ajustes.vazio().comAjuste(HOJE,
                Collections.singletonList(entrada()));

        assertEquals("", Modo.marcaAjuste(false, Pausa.nenhuma(), com, HOJE));
    }

    @Test public void pausaAtivaApagaMarca() {
        Ajustes com = Ajustes.vazio().comAjuste(HOJE,
                Collections.singletonList(entrada()));
        Pausa pausa = Pausa.nova(HOJE.minusDays(1), HOJE.plusDays(1));

        assertEquals("", Modo.marcaAjuste(true, pausa, com, HOJE));
    }

    @Test public void ajusteMarcaAdjusted() {
        Ajustes com = Ajustes.vazio().comAjuste(HOJE,
                Collections.singletonList(entrada()));

        assertEquals("adjusted", Modo.marcaAjuste(true, Pausa.nenhuma(), com, HOJE));
    }

    @Test public void trocaMarcaSwappedInclusiveCauda() {
        Ajustes troca = Ajustes.vazio().comTroca(HOJE, HOJE.plusDays(2));

        assertEquals("swapped", Modo.marcaAjuste(true, Pausa.nenhuma(), troca, HOJE));
        assertEquals("swapped",
                Modo.marcaAjuste(true, Pausa.nenhuma(), troca, HOJE.plusDays(1)));
        assertEquals("swapped",
                Modo.marcaAjuste(true, Pausa.nenhuma(), troca, HOJE.plusDays(2)));
        assertEquals("swapped",
                Modo.marcaAjuste(true, Pausa.nenhuma(), troca, HOJE.plusDays(3)));
        assertEquals("",
                Modo.marcaAjuste(true, Pausa.nenhuma(), troca, HOJE.plusDays(4)));
    }
}
