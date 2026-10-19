package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** O formato da cópia: uma chave por linha, com o tipo na frente. */
public class PrefsBackupTest {

    @Test
    public void idaEVoltaMantemOsTipos() {
        Map<String, Object> antes = new HashMap<>();
        antes.put("color_combo", 2);
        antes.put("font_scale", 1.45f);
        antes.put("wallpaper_solidario", true);
        antes.put("favorites", "com.a/b\ncom.c/d");

        Map<String, Object> depois = PrefsBackup.parse(PrefsBackup.serialize(antes));

        assertEquals(2, depois.get("color_combo"));
        assertEquals(1.45f, depois.get("font_scale"));
        assertEquals(true, depois.get("wallpaper_solidario"));
        assertEquals("com.a/b\ncom.c/d", depois.get("favorites"));
    }

    @Test
    public void aBarraDeTabDoValorNaoQuebraALinha() {
        Map<String, Object> antes = new HashMap<>();
        antes.put("favorites", "com.a/b\tcom.c/d");

        Map<String, Object> depois = PrefsBackup.parse(PrefsBackup.serialize(antes));

        assertEquals("com.a/b\tcom.c/d", depois.get("favorites"));
    }

    @Test
    public void linhaQuebradaNaoEntra() {
        Map<String, Object> valores = PrefsBackup.parse(
                "# um comentario\n"
                        + "lixo\n"
                        + "s\tcolor_combo\t2\n"
                        + "i\tfonte\tnao_e_numero\n");

        assertEquals(1, valores.size());
        assertEquals("2", valores.get("color_combo"));
    }

    @Test
    public void textoVazioNaoTemNada() {
        assertTrue(PrefsBackup.parse("").isEmpty());
        assertTrue(PrefsBackup.parse(null).isEmpty());
    }
}
