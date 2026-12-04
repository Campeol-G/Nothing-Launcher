package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

/** The pause budgets: 2 days minimum, 45 total, one at a time, cooldown after. */
public class PausaRegrasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 29);

    @Test public void minimoDedoisDias() {
        assertNull(PausaRegras.validarCriacao(
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 3), HOJE, null));
        assertEquals("Pause needs at least 2 days",
                PausaRegras.validarCriacao(
                        LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 2), HOJE, null));
    }

    @Test public void comecaAmanhaOuDepois() {
        assertEquals("Pause starts tomorrow or later",
                PausaRegras.validarCriacao(
                        HOJE, HOJE.plusDays(2), HOJE, null));
        assertNull(PausaRegras.validarCriacao(
                HOJE.plusDays(1), HOJE.plusDays(3), HOJE, null));
    }

    @Test public void tetoDe45Dias() {
        assertNull(PausaRegras.validarCriacao(
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 12, 16), HOJE, null));
        assertEquals("Pause is 45 days at most",
                PausaRegras.validarCriacao(
                        LocalDate.of(2026, 11, 2), LocalDate.of(2026, 12, 17), HOJE, null));
    }

    @Test public void cooldownDeTresDias() {
        LocalDate anteriorFim = LocalDate.of(2026, 11, 6);
        assertEquals("Next pause starts 3 days after the previous one",
                PausaRegras.validarCriacao(
                        LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 10), HOJE,
                        anteriorFim));
        assertNull(PausaRegras.validarCriacao(
                LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 10), HOJE,
                anteriorFim));
    }

    @Test public void extensaoDeUmASeteDias() {
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);
        assertNull(PausaRegras.validarExtensao(pausa, 7));
        assertEquals("Extension is 1 to 7 days",
                PausaRegras.validarExtensao(pausa, 0));
        assertEquals("Extension is 1 to 7 days",
                PausaRegras.validarExtensao(pausa, 8));
    }

    @Test public void extensaoAteTresVezesETeto() {
        Pausa cheia = Pausa.ler("2026-11-02", "2026-12-11", 3, 0);
        assertEquals("Pause extends 3 times at most",
                PausaRegras.validarExtensao(cheia, 1));
        Pausa quase = Pausa.ler("2026-11-02", "2026-12-11", 2, 0);
        assertEquals("Pause is 45 days at most",
                PausaRegras.validarExtensao(quase, 7));
        assertNull(PausaRegras.validarExtensao(quase, 5));
    }

    @Test public void edicaoAtivaAteDuasVezes() {
        assertTrue(PausaRegras.podeEditarAtiva(Pausa.ler("2026-11-02", "2026-11-06", 0, 1)));
        assertFalse(PausaRegras.podeEditarAtiva(Pausa.ler("2026-11-02", "2026-11-06", 0, 2)));
    }
}
