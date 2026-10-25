package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * As faixas de borda que pertencem ao sistema ou a um gesto fixo. A conta vive
 * fora da View para poder ser testada sem aparelho.
 */
public class EdgeGesturePolicyTest {

    private static final float DENSIDADE = 2.75f;
    private static final int ALTURA = 2400;
    private static final int LARGURA = 1080;

    @Test public void topoUsaOitoPorCentoDaAltura() {
        assertEquals(192, EdgeGesturePolicy.topExclusionPx(ALTURA, DENSIDADE));
    }

    @Test public void topoTemPisoDe24Dp() {
        // Tela baixa: 8% dariam menos que o piso.
        assertEquals(66, EdgeGesturePolicy.topExclusionPx(200, DENSIDADE));
    }

    @Test public void toqueNoTopoEntraNaFaixa() {
        assertTrue(EdgeGesturePolicy.startsInTopExclusion(0f, ALTURA, DENSIDADE));
        assertTrue(EdgeGesturePolicy.startsInTopExclusion(191f, ALTURA, DENSIDADE));
        assertFalse(EdgeGesturePolicy.startsInTopExclusion(192f, ALTURA, DENSIDADE));
    }

    @Test public void lateraisUsamOitoPorCentoDaLargura() {
        assertEquals(86, EdgeGesturePolicy.sideZonePx(LARGURA, DENSIDADE));
    }

    @Test public void lateraisTemPisoDe24Dp() {
        assertEquals(66, EdgeGesturePolicy.sideZonePx(320, DENSIDADE));
    }

    @Test public void toqueNaBordaEsquerdaEntraNaFaixa() {
        assertTrue(EdgeGesturePolicy.startsInSideZone(0f, LARGURA, DENSIDADE));
        assertTrue(EdgeGesturePolicy.startsInSideZone(85f, LARGURA, DENSIDADE));
        assertFalse(EdgeGesturePolicy.startsInSideZone(86f, LARGURA, DENSIDADE));
    }

    @Test public void toqueNaBordaDireitaEntraNaFaixa() {
        assertTrue(EdgeGesturePolicy.startsInSideZone(1080f, LARGURA, DENSIDADE));
        assertTrue(EdgeGesturePolicy.startsInSideZone(995f, LARGURA, DENSIDADE));
        assertFalse(EdgeGesturePolicy.startsInSideZone(994f, LARGURA, DENSIDADE));
    }

    @Test public void centroNaoEntraNaFaixaLateral() {
        assertFalse(EdgeGesturePolicy.startsInSideZone(540f, LARGURA, DENSIDADE));
    }

    @Test public void topoSoBloqueiaParaBaixo() {
        assertTrue(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, true, false));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, true, false));
    }

    @Test public void baixoSoBloqueiaParaCima() {
        assertTrue(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, false, true));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, false, true));
    }

    @Test public void foraDasFaixasNaoBloqueia() {
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_DOWN, false, false));
        assertFalse(EdgeGesturePolicy.systemZoneBlocks(
                EdgeGestureLayout.DIRECTION_UP, false, false));
    }
}
