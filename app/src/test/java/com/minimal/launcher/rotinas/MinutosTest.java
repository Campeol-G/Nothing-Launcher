package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * The clock as a number: the parser needs one answer for "08:05" and the same
 * answer for "8:05", because the person types both.
 */
public class MinutosTest {

    @Test public void leHoraDeUmEDoisDigitos() {
        assertEquals(485, Minutos.deTexto("08:05", false));
        assertEquals(485, Minutos.deTexto("8:05", false));
    }

    @Test public void aceita24SomenteQuandoPedido() {
        assertEquals(1440, Minutos.deTexto("24:00", true));
        assertEquals(-1, Minutos.deTexto("24:00", false));
        assertEquals(-1, Minutos.deTexto("24:01", true));
    }

    @Test public void recusaForaDaFaixaEFormatoErrado() {
        assertEquals(-1, Minutos.deTexto("24:00", false));
        assertEquals(-1, Minutos.deTexto("08:60", false));
        assertEquals(-1, Minutos.deTexto("8:5", false));
        assertEquals(-1, Minutos.deTexto("", false));
        assertEquals(-1, Minutos.deTexto("08:05:00", false));
    }

    @Test public void formataComDoisDigitos() {
        assertEquals("08:05", Minutos.texto(485));
        assertEquals("00:00", Minutos.texto(0));
        assertEquals("24:00", Minutos.texto(1440));
    }
}
