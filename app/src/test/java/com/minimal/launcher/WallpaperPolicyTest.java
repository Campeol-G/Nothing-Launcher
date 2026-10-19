package com.minimal.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Quando o app deve repintar o wallpaper do aparelho.
 *
 * O Android pode mostrar um diálogo de confirmação, e um a cada troca de cor
 * seria pior que o problema: só repinta quando o fundo pedido é diferente.
 */
public class WallpaperPolicyTest {

    private static final int CREME = 0xFFF4EFE3;
    private static final int PRETO = 0xFF000000;

    @Test public void desligadoNuncaRepinta() {
        assertFalse(WallpaperPolicy.deveRepintar(false, CREME, PRETO));
    }

    @Test public void ligadoComCorDiferenteRepinta() {
        assertTrue(WallpaperPolicy.deveRepintar(true, CREME, PRETO));
    }

    @Test public void ligadoComAMesmaCorNaoRepinta() {
        // Repintar o mesmo geraria um diálogo para não mudar nada.
        assertFalse(WallpaperPolicy.deveRepintar(true, CREME, CREME));
    }

    @Test public void semCorAnteriorRepintaSempre() {
        // Primeira vez: não se sabe o que está lá, assume-se que tem algo.
        assertTrue(WallpaperPolicy.deveRepintar(true, CREME, 0));
    }

    @Test public void soImportaOsCanaisDeCor() {
        // O wallpaper não tem alpha: comparar o alpha faria a mesma cor parecer
        // diferente e repintar à toa.
        assertFalse(WallpaperPolicy.deveRepintar(true, 0xFFF4EFE3, 0x00F4EFE3));
    }
}