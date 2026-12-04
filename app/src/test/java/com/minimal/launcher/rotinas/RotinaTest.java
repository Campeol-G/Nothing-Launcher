package com.minimal.launcher.rotinas;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;

import org.junit.Test;

/** The weekly entry: which dates start it, and when the midnight span ends. */
public class RotinaTest {

    private static final LocalDate DATA_SEGUNDA = LocalDate.of(2026, 10, 26);
    private static final LocalDate DATA_TERCA = DATA_SEGUNDA.plusDays(1);

    private static Rotina diaria(int inicio, int fim) {
        return new Rotina(Dias.TODOS, inicio, fim, "estudo");
    }

    private static LocalDateTime em(LocalDate data, int hora, int minuto) {
        return data.atTime(hora, minuto);
    }

    @Test public void inicioIncluidoFimExcluido() {
        Rotina rotina = diaria(8 * 60, 12 * 60);

        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 8, 0)));
        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 11, 59)));
        assertFalse(rotina.ativaEm(em(DATA_SEGUNDA, 7, 59)));
        assertFalse(rotina.ativaEm(em(DATA_SEGUNDA, 12, 0)));
    }

    @Test public void atravessaMeiaNoite() {
        Rotina rotina = new Rotina(EnumSet.of(MONDAY), 23 * 60, 7 * 60, "sono");

        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 23, 0)));
        assertTrue(rotina.ativaEm(em(DATA_TERCA, 6, 59)));
        assertFalse(rotina.ativaEm(em(DATA_TERCA, 7, 0)));
    }

    @Test public void fim24TerminaNaMeiaNoite() {
        Rotina rotina = new Rotina(Dias.TODOS, 23 * 60, Minutos.DIA, "leitura");
        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 23, 59)));
        assertFalse(rotina.ativaEm(em(DATA_TERCA, 0, 0)));
    }

    @Test public void diaEscritoEDiaDeInicio() {
        LocalDate sabado = DATA_SEGUNDA.plusDays(5);
        LocalDate domingo = DATA_SEGUNDA.plusDays(6);
        Rotina rotina = new Rotina(EnumSet.of(SATURDAY, SUNDAY), 23 * 60, 7 * 60, "sono");

        assertFalse(rotina.ativaEm(em(DATA_SEGUNDA, 23, 30)));
        assertTrue(rotina.ativaEm(em(domingo, 23, 30)));
        assertFalse(rotina.ativaEm(em(sabado, 6, 59)));
        assertTrue(rotina.ativaEm(em(domingo, 6, 59)));
        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 6, 59)));
        assertFalse(rotina.ativaEm(em(DATA_SEGUNDA, 7, 0)));
    }

    @Test public void caudaDeOntemSoValeNoDiaSeguinte() {
        Rotina rotina = new Rotina(EnumSet.of(MONDAY), 23 * 60, 7 * 60, "sono");

        assertFalse(rotina.ativaEm(em(DATA_SEGUNDA, 6, 59)));
        assertTrue(rotina.ativaEm(em(DATA_TERCA, 6, 59)));
    }

    @Test public void diaInteiroCobreAteAMeiaNoiteSeguinte() {
        Rotina rotina = new Rotina(EnumSet.of(MONDAY), 0, Minutos.DIA, "viagem");

        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 0, 0)));
        assertTrue(rotina.ativaEm(em(DATA_SEGUNDA, 23, 59)));
        assertFalse(rotina.ativaEm(em(DATA_TERCA, 0, 0)));
    }

    @Test public void chaveCarregaADataDeInicio() {
        Rotina rotina = new Rotina(EnumSet.of(MONDAY), 23 * 60, 7 * 60, "sono");
        String chave = rotina.chave(DATA_SEGUNDA);

        assertTrue(chave.contains("2026-10-26"));
        assertTrue(chave.contains("seg"));
        assertTrue(chave.contains("23:00-07:00"));
        assertEquals(chave, rotina.chave(DATA_SEGUNDA));
        assertFalse(chave.equals(rotina.chave(DATA_TERCA)));
    }

    @Test public void recusaDuracaoZero() {
        assertThrows(IllegalArgumentException.class,
                () -> new Rotina(Dias.TODOS, 8 * 60, 8 * 60, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> new Rotina(EnumSet.noneOf(java.time.DayOfWeek.class),
                        8 * 60, 9 * 60, "x"));
    }

    @Test public void recusaHoraForaDaFaixa() {
        assertThrows(IllegalArgumentException.class,
                () -> new Rotina(Dias.TODOS, Minutos.DIA, 60, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> new Rotina(Dias.TODOS, 60, 0, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> new Rotina(Dias.TODOS, 60, Minutos.DIA + 1, "x"));
    }
}
