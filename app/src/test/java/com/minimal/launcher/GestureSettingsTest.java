package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A preferência é uma chave de texto no backup; o resto do app só deve ver o
 * enum. Testar o parse aqui evita que um valor antigo vire uma direção errada.
 */
public class GestureSettingsTest {

    @Test
    public void leAsTresDirecoesDeRecentes() {
        assertEquals(GestureSettings.Horizontal.LEFT,
                GestureSettings.Horizontal.fromKey("left"));
        assertEquals(GestureSettings.Horizontal.RIGHT,
                GestureSettings.Horizontal.fromKey("right"));
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey("both"));
    }

    @Test
    public void leAsTresDirecoesDeBusca() {
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey("up"));
        assertEquals(GestureSettings.Vertical.DOWN,
                GestureSettings.Vertical.fromKey("down"));
        assertEquals(GestureSettings.Vertical.BOTH,
                GestureSettings.Vertical.fromKey("both"));
    }

    @Test
    public void valorAusenteOuInvalidoUsaOPadrao() {
        // Recentes sempre abriu para os dois lados; busca sempre abriu para cima.
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey(null));
        assertEquals(GestureSettings.Horizontal.BOTH,
                GestureSettings.Horizontal.fromKey("qualquer"));
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey(null));
        assertEquals(GestureSettings.Vertical.UP,
                GestureSettings.Vertical.fromKey("lado"));
    }

    @Test
    public void cadaPreferenciaLiberaSoAsSuasDirecoes() {
        assertTrue(GestureSettings.Horizontal.LEFT.allowsLeft());
        assertFalse(GestureSettings.Horizontal.LEFT.allowsRight());

        assertFalse(GestureSettings.Horizontal.RIGHT.allowsLeft());
        assertTrue(GestureSettings.Horizontal.RIGHT.allowsRight());

        assertTrue(GestureSettings.Horizontal.BOTH.allowsLeft());
        assertTrue(GestureSettings.Horizontal.BOTH.allowsRight());

        assertTrue(GestureSettings.Vertical.UP.allowsUp());
        assertFalse(GestureSettings.Vertical.UP.allowsDown());

        assertFalse(GestureSettings.Vertical.DOWN.allowsUp());
        assertTrue(GestureSettings.Vertical.DOWN.allowsDown());

        assertTrue(GestureSettings.Vertical.BOTH.allowsUp());
        assertTrue(GestureSettings.Vertical.BOTH.allowsDown());
    }

    @Test
    public void aChaveGravadaEaMesmaQueSeLe() {
        for (GestureSettings.Horizontal value : GestureSettings.Horizontal.values()) {
            assertEquals(value, GestureSettings.Horizontal.fromKey(value.key()));
        }
        for (GestureSettings.Vertical value : GestureSettings.Vertical.values()) {
            assertEquals(value, GestureSettings.Vertical.fromKey(value.key()));
        }
    }
}
