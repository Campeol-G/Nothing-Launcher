package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.Test;

/** When a pending schedule becomes the active one: only at midnight, only once. */
public class RascunhoTest {

    private static final long MEIA_NOITE = 1_800_000_000_000L;

    @Test public void rascunhoVenceNaMeiaNoite() {
        assertFalse(Rascunho.vencido(true, true, MEIA_NOITE, MEIA_NOITE - 1, false));
        assertTrue(Rascunho.vencido(true, true, MEIA_NOITE, MEIA_NOITE, false));
        assertTrue(Rascunho.vencido(true, true, MEIA_NOITE, MEIA_NOITE + 1, false));
    }

    @Test public void rascunhoFalhouNaoVence() {
        assertFalse(Rascunho.vencido(true, true, MEIA_NOITE, MEIA_NOITE, true));
    }

    @Test public void rotinasDesligadasNaoPromovem() {
        assertFalse(Rascunho.vencido(false, true, MEIA_NOITE, MEIA_NOITE, false));
    }

    @Test public void semRascunhoNaoPromove() {
        assertFalse(Rascunho.vencido(true, false, MEIA_NOITE, MEIA_NOITE, false));
    }

    @Test public void meiaNoiteUsaOFuso() {
        ZoneId novaYork = ZoneId.of("America/New_York");
        LocalDateTime agora = LocalDateTime.of(2026, 10, 26, 23, 30);
        long esperado = LocalDate.of(2026, 10, 27)
                .atStartOfDay(novaYork).toInstant().toEpochMilli();

        assertEquals(esperado, Rascunho.meiaNoiteDepois(agora, novaYork));
    }

    @Test public void meiaNoiteDepoisDaMeiaNoiteEhODiaSeguinte() {
        ZoneId novaYork = ZoneId.of("America/New_York");
        LocalDateTime agora = LocalDateTime.of(2026, 10, 27, 0, 0);
        long resultado = Rascunho.meiaNoiteDepois(agora, novaYork);

        LocalDateTime local = Instant.ofEpochMilli(resultado).atZone(novaYork).toLocalDateTime();
        assertEquals(LocalDateTime.of(2026, 10, 28, 0, 0), local);
    }

    @Test public void meiaNoiteComHorarioDeVeraoNaoSome() {
        ZoneId novaYork = ZoneId.of("America/New_York");
        // Spring forward: 2026-03-08 starts with 00:00 EST; 02:00 does not exist.
        LocalDateTime agora = LocalDateTime.of(2026, 3, 7, 23, 30);
        long resultado = Rascunho.meiaNoiteDepois(agora, novaYork);

        LocalDateTime local = Instant.ofEpochMilli(resultado).atZone(novaYork).toLocalDateTime();
        assertEquals(LocalDateTime.of(2026, 3, 8, 0, 0), local);

        // Fall back: 2026-11-01 has two 01:00s, but midnight is still unique.
        LocalDateTime outono = LocalDateTime.of(2026, 10, 31, 23, 30);
        LocalDateTime localOutono = Instant.ofEpochMilli(
                Rascunho.meiaNoiteDepois(outono, novaYork)).atZone(novaYork).toLocalDateTime();
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), localOutono);
    }
}
