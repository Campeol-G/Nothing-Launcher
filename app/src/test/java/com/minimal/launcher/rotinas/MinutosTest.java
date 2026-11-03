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

    @Test public void relogioDeFimDoDiaAbreAs2359() {
        // The clock has no midnight: an end of the day opens at 23:59, and that
        // minute means the end of the day again.
        assertEquals(23, Minutos.horaDoRelogio(Minutos.DIA));
        assertEquals(59, Minutos.minutoDoRelogio(Minutos.DIA));
        assertEquals(23, Minutos.horaDoRelogio(Minutos.DIA - 1));
        assertEquals(59, Minutos.minutoDoRelogio(Minutos.DIA - 1));
        assertEquals(8, Minutos.horaDoRelogio(8 * 60));
        assertEquals(0, Minutos.minutoDoRelogio(8 * 60));
    }

    @Test public void fimConfirmadoAs2359EOUMediaNoiteEOMesmoFimDeDia() {
        assertEquals(Minutos.DIA, Minutos.minutosConfirmados(23, 59, true));
        assertEquals(Minutos.DIA, Minutos.minutosConfirmados(0, 0, true));
        assertEquals(8 * 60, Minutos.minutosConfirmados(8, 0, false));
        assertEquals(8 * 60, Minutos.minutosConfirmados(8, 0, true));
        assertEquals(8 * 60 + 30, Minutos.minutosConfirmados(8, 30, true));
    }
}
