package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LauncherUtilsTest {

    @Test public void alturaUtilDescontaOsInsets() {
        assertEquals(2250, LauncherUtils.contentHeightPx(2400, 100, 50));
    }

    @Test public void alturaUtilNuncaFicaNegativa() {
        assertEquals(0, LauncherUtils.contentHeightPx(100, 80, 80));
    }

    @Test public void cabecalhoUsaVinteEOitoPorCento() {
        assertEquals(134, LauncherUtils.headerHeightPx(480, 60, 400));
    }

    @Test public void cabecalhoRespeitaMinimoEMaximo() {
        assertEquals(60, LauncherUtils.headerHeightPx(100, 60, 400));
        assertEquals(400, LauncherUtils.headerHeightPx(2000, 60, 400));
    }

    @Test public void minimoVenceQuandoOMaximoNaoCabe() {
        // Faixa impossível: a lista é que rola, não o relógio que some.
        assertEquals(60, LauncherUtils.headerHeightPx(100, 60, 40));
    }

    @Test public void mostraSomenteOsFavoritosQueCabem() {
        assertEquals(7, LauncherUtils.favoritesToShow(7, 10, 5, 14));
    }

    @Test public void mostraOMinimoERolaQuandoNemOMinimoCabe() {
        assertEquals(5, LauncherUtils.favoritesToShow(2, 10, 5, 14));
        assertTrue(LauncherUtils.favoritesListScrolls(2, 10, 5));
    }

    @Test public void mostraTodosQuandoHaMenosQueOMinimo() {
        assertEquals(3, LauncherUtils.favoritesToShow(2, 3, 5, 14));
        assertTrue(LauncherUtils.favoritesListScrolls(2, 3, 5));
    }

    @Test public void respeitaOTetoDeQuatorze() {
        assertEquals(14, LauncherUtils.favoritesToShow(20, 30, 5, 14));
    }

    @Test public void listaNaoRolaQuandoTudoCabe() {
        assertFalse(LauncherUtils.favoritesListScrolls(7, 10, 5));
        assertFalse(LauncherUtils.favoritesListScrolls(7, 5, 5));
    }

    @Test public void tecladoNaoSomaComABarraDeNavegacao() {
        assertEquals(900 + 10, LauncherUtils.bottomInsetPx(48, 900, 10));
        assertEquals(48 + 10, LauncherUtils.bottomInsetPx(48, 0, 10));
        assertEquals(900 + 10, LauncherUtils.bottomInsetPx(0, 900, 10));
    }

    @Test public void dataNumericaQuandoPorExtensoNaoCabeNoPiso() {
        assertTrue(LauncherUtils.useNumericDate(false, 500f, 400f));
        assertFalse(LauncherUtils.useNumericDate(false, 400f, 400f));
        assertTrue(LauncherUtils.useNumericDate(true, 10f, 400f));
    }

    @Test public void telasDeReferenciaNaoProduzemFaixaNegativa() {
        int[] alturas = {480, 640, 914, 320, 360, 411};
        float[] escalas = {1.0f, 1.3f, 2.1f};
        for (int altura : alturas) {
            for (float escala : escalas) {
                int linha = Math.round(22f * escala + 2f * 10f);
                int conteudo = LauncherUtils.contentHeightPx(altura, 24, 48);
                int minimo = 20 + 2 * 24;
                int maximo = conteudo - 20 - linha;
                int cabecalho = LauncherUtils.headerHeightPx(conteudo, minimo, maximo);
                assertTrue(cabecalho >= Math.min(minimo, maximo));
                assertTrue(cabecalho - 20 > 0);
            }
        }
    }
}
