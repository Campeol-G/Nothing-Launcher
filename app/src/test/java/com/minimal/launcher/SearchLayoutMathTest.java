package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * O resultado único deve ficar o mais perto possível do centro da tela, mas
 * nunca atrás do teclado. A conta é pura para poder ser testada sem janela.
 */
public class SearchLayoutMathTest {

    private static final int TOPO = 300;
    private static final int MARGEM = 24;

    @Test public void centroDaTelaQuandoCabe() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOPO, 1500, 200, 1200, MARGEM);

        assertEquals(1200, placement.centerY);
        assertEquals(1200, placement.viewHeight);
        assertEquals(300f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void grudaAcimaDoTecladoQuandoOCentroNaoCabe() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOPO, 1100, 200, 1200, MARGEM);

        // maxCenter = 1100 - 24 - 100.
        assertEquals(976, placement.centerY);
        assertEquals(276f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void grudaAbaixoDaBarraQuandoOCentroFicaAlto() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                900, 2000, 200, 1000, MARGEM);

        // minCenter = 900 + 24 + 100.
        assertEquals(1024, placement.centerY);
        assertEquals(-426f, placement.translationY, 0.01f);
        assertFalse(placement.scrolls);
    }

    @Test public void conteudoQueNaoCabeViraScroll() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOPO, 1200, 1200, 750, MARGEM);

        // 1200 + 2*24 > 900: começa no topo e rola.
        assertTrue(placement.scrolls);
        assertEquals(1248, placement.viewHeight);
        assertEquals(0f, placement.translationY, 0.01f);
        assertEquals(TOPO + MARGEM + 600, placement.centerY);
    }

    @Test public void conteudoNoLimiteAindaNaoRola() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOPO, 1500, 1152, 1200, MARGEM);

        // 1152 + 48 == 1200: cabe exatamente, com uma margem de cada lado.
        assertFalse(placement.scrolls);
        assertEquals(1200, placement.viewHeight);
    }

    @Test public void telaSemAlturaNaoQuebra() {
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                TOPO, TOPO, 200, 1200, MARGEM);

        assertTrue(placement.scrolls);
        assertEquals(248, placement.viewHeight);
        assertEquals(0f, placement.translationY, 0.01f);
    }
}
