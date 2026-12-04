package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class DuracaoAtritoTest {

    @Test public void esperaDe60sEmSegundos() {
        assertEquals(60_000L, DuracaoAtrito.ESPERA_60_MS);
        assertEquals(60, DuracaoAtrito.segundosDe(DuracaoAtrito.ESPERA_60_MS));
    }

    @Test public void esperaDe30sEmSegundos() {
        assertEquals(30_000L, DuracaoAtrito.ESPERA_30_MS);
        assertEquals(30, DuracaoAtrito.segundosDe(DuracaoAtrito.ESPERA_30_MS));
    }

    @Test public void segundosRestantesArredondamParaCima() {
        assertEquals(30, DuracaoAtrito.segundosRestantes(30_000L, 0L));
        assertEquals(30, DuracaoAtrito.segundosRestantes(30_000L, 1L));
        assertEquals(0, DuracaoAtrito.segundosRestantes(30_000L, 30_000L));
        assertEquals(0, DuracaoAtrito.segundosRestantes(30_000L, 99_000L));
    }
}
