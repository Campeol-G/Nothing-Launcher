package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

/** The planned pause as data: ISO dates in, active/future answers out. */
public class PausaTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 2);
    private static final LocalDate FIM = LocalDate.of(2026, 11, 6);

    private static Pausa pausa() {
        return Pausa.ler("2026-11-02", "2026-11-06", 0, 0);
    }

    @Test public void nenhumaNaoExiste() {
        Pausa pausa = Pausa.nenhuma();

        assertFalse(pausa.existe());
        assertEquals(0, pausa.diasTotal());
        assertFalse(pausa.ativaEm(INICIO));
    }

    @Test public void cobreInicioEFim() {
        Pausa pausa = pausa();

        assertTrue(pausa.existe());
        assertTrue(pausa.ativaEm(INICIO));
        assertTrue(pausa.ativaEm(LocalDate.of(2026, 11, 4)));
        assertTrue(pausa.ativaEm(FIM));
        assertFalse(pausa.ativaEm(LocalDate.of(2026, 11, 1)));
        assertFalse(pausa.ativaEm(LocalDate.of(2026, 11, 7)));
        assertEquals(5, pausa.diasTotal());
    }

    @Test public void futuraSoDepoisDeHoje() {
        Pausa pausa = pausa();

        assertTrue(pausa.futuraEm(LocalDate.of(2026, 11, 1)));
        assertFalse(pausa.futuraEm(INICIO));
        assertFalse(pausa.futuraEm(FIM));
    }

    @Test public void textoVazioOuInvalidoEhNenhuma() {
        assertFalse(Pausa.ler("", "", 0, 0).existe());
        assertFalse(Pausa.ler(null, null, 0, 0).existe());
        assertFalse(Pausa.ler("06-11-2026", "2026-11-02", 0, 0).existe());
        assertFalse(Pausa.ler("2026-11-06", "2026-11-02", 0, 0).existe());
    }
}
