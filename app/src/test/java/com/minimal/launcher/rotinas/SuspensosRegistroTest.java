package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * The record of what this app suspended. It is read before every reconciliation,
 * so a malformed line must never take the whole list down with it.
 */
public class SuspensosRegistroTest {

    @Test public void parseLePacoteETimestamp() {
        List<SuspensosRegistro> lidos = SuspensosRegistro.parse(
                "com.instagram.android|1700000000000\n"
                        + "com.zhiliaoapp.musically|1700000001000\n");

        assertEquals(2, lidos.size());
        assertEquals("com.instagram.android", lidos.get(0).pacote);
        assertEquals(1700000000000L, lidos.get(0).quando);
        assertEquals("com.zhiliaoapp.musically", lidos.get(1).pacote);
    }

    @Test public void parseIgnoraLinhaMalformada() {
        List<SuspensosRegistro> lidos = SuspensosRegistro.parse(
                "\n"
                        + "sem pipe\n"
                        + "|123\n"
                        + "pacote|nao numero\n"
                        + "com.instagram.android|1700000000000\n"
                        + "   \n");

        assertEquals(1, lidos.size());
        assertEquals("com.instagram.android", lidos.get(0).pacote);
    }

    @Test public void pacoteDuplicadoFicaComUltimoTimestamp() {
        List<SuspensosRegistro> lidos = SuspensosRegistro.parse(
                "a|1\nb|2\na|3\n");

        assertEquals(2, lidos.size());
        // The first position is kept: the file is not reordered by an update.
        assertEquals("a", lidos.get(0).pacote);
        assertEquals(3L, lidos.get(0).quando);
        assertEquals("b", lidos.get(1).pacote);
    }

    @Test public void serializaComNewlineFinal() {
        String texto = SuspensosRegistro.serializar(Arrays.asList(
                new SuspensosRegistro("a", 1L),
                new SuspensosRegistro("b", 2L)));

        assertEquals("a|1\nb|2\n", texto);
        assertTrue(texto.endsWith("\n"));
    }

    @Test public void listaVaziaViraStringVazia() {
        assertEquals("", SuspensosRegistro.serializar(Collections.emptyList()));
    }

    @Test public void roundTrip() {
        List<SuspensosRegistro> antes = Arrays.asList(
                new SuspensosRegistro("com.instagram.android", 1700000000000L),
                new SuspensosRegistro("com.zhiliaoapp.musically", 1700000001000L));

        List<SuspensosRegistro> depois = SuspensosRegistro.parse(
                SuspensosRegistro.serializar(antes));

        assertEquals(antes.size(), depois.size());
        for (int i = 0; i < antes.size(); i++) {
            assertEquals(antes.get(i).pacote, depois.get(i).pacote);
            assertEquals(antes.get(i).quando, depois.get(i).quando);
        }
    }

    @Test public void parseDeNuloEhVazio() {
        assertTrue(SuspensosRegistro.parse(null).isEmpty());
        assertTrue(SuspensosRegistro.parse("").isEmpty());
    }
}
