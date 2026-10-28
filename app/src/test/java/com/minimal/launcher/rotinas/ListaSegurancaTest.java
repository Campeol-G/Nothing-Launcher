package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/** The packages routines may never touch: the phone must still be able to call. */
public class ListaSegurancaTest {

    private static Set<String> seguros(String... pacotes) {
        return new LinkedHashSet<>(Arrays.asList(pacotes));
    }

    @Test public void pacoteSeguroEhFiltrado() {
        Set<String> seguros = seguros("com.android.systemui", "com.android.phone");

        assertTrue(ListaSeguranca.seguro("com.android.systemui", seguros));
        assertTrue(ListaSeguranca.seguro("com.android.phone", seguros));
        assertFalse(ListaSeguranca.seguro("com.instagram.android", seguros));
    }

    @Test public void pacoteComumPassa() {
        List<String> filtrados = ListaSeguranca.filtrar(
                Arrays.asList("com.instagram.android", "com.whatsapp"),
                seguros("com.android.systemui"));

        assertEquals(Arrays.asList("com.instagram.android", "com.whatsapp"), filtrados);
    }

    @Test public void listaVaziaDeSegurosNaoFiltraNada() {
        List<String> pacotes = Arrays.asList("a", "b", "c");

        assertEquals(pacotes, ListaSeguranca.filtrar(pacotes, Collections.emptySet()));
    }

    @Test public void filtroPreservaOrdem() {
        List<String> filtrados = ListaSeguranca.filtrar(
                Arrays.asList("a", "systemui", "b", "phone", "c"),
                seguros("phone", "systemui"));

        assertEquals(Arrays.asList("a", "b", "c"), filtrados);
    }

    @Test public void pacoteNuloNaoEhSeguro() {
        assertFalse(ListaSeguranca.seguro("", seguros("a")));
        assertFalse(ListaSeguranca.seguro("a", Collections.emptySet()));
    }
}
