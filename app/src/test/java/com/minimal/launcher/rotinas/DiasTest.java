package com.minimal.launcher.rotinas;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SUNDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.EnumSet;

import org.junit.Test;

/**
 * The day tokens: Portuguese abbreviations with a canonical order, so the same
 * set always writes back the same way.
 */
public class DiasTest {

    @Test public void semDiasSignificaTodos() {
        assertEquals(Dias.TODOS, Dias.deTexto(""));
    }

    @Test public void leFaixaELista() {
        assertEquals(EnumSet.of(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY),
                Dias.deTexto("seg-sex"));
        assertEquals(EnumSet.of(MONDAY, WEDNESDAY, FRIDAY),
                Dias.deTexto("seg,qua,sex"));
        assertEquals(EnumSet.of(MONDAY, TUESDAY, WEDNESDAY, FRIDAY),
                Dias.deTexto("seg-qua,sex"));
    }

    @Test public void faixaNaoDaAVolta() {
        assertNull(Dias.deTexto("sex-seg"));
    }

    @Test public void textoCanonico() {
        assertEquals("", Dias.texto(Dias.TODOS));
        assertEquals("seg-sex", Dias.texto(EnumSet.range(MONDAY, FRIDAY)));
        assertEquals("seg,qua,sex", Dias.texto(EnumSet.of(MONDAY, WEDNESDAY, FRIDAY)));
        assertEquals("dom", Dias.texto(EnumSet.of(SUNDAY)));
    }
}
