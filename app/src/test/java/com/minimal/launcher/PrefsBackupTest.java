package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** The backup format: one key per line, with the type in front. */
public class PrefsBackupTest {

    @Test
    public void roundTripKeepsTheTypes() {
        Map<String, Object> before = new HashMap<>();
        before.put("color_combo", 2);
        before.put("font_scale", 1.45f);
        before.put("wallpaper_solidario", true);
        before.put("favorites", "com.a/b\ncom.c/d");

        Map<String, Object> after = PrefsBackup.parse(PrefsBackup.serialize(before));

        assertEquals(2, after.get("color_combo"));
        assertEquals(1.45f, after.get("font_scale"));
        assertEquals(true, after.get("wallpaper_solidario"));
        assertEquals("com.a/b\ncom.c/d", after.get("favorites"));
    }

    @Test
    public void tabInsideTheValueDoesNotBreakTheLine() {
        Map<String, Object> before = new HashMap<>();
        before.put("favorites", "com.a/b\tcom.c/d");

        Map<String, Object> after = PrefsBackup.parse(PrefsBackup.serialize(before));

        assertEquals("com.a/b\tcom.c/d", after.get("favorites"));
    }

    @Test
    public void brokenLineIsSkipped() {
        Map<String, Object> values = PrefsBackup.parse(
                "# a comment\n"
                        + "junk\n"
                        + "s\tcolor_combo\t2\n"
                        + "i\tfont\tnot_a_number\n");

        assertEquals(1, values.size());
        assertEquals("2", values.get("color_combo"));
    }

    @Test
    public void emptyTextHasNothing() {
        assertTrue(PrefsBackup.parse("").isEmpty());
        assertTrue(PrefsBackup.parse(null).isEmpty());
    }

    @Test
    public void importacaoMantemTextoValido() {
        Map<String, Object> values = new HashMap<>();
        String texto = "rotina normal\n  seg 08:00-12:00 estudo\n"
                + "bloco estudo\n  dnd: alarmes\n";
        values.put("rotinas_ativa", texto);

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(texto, preparado.get("rotinas_ativa"));
    }

    @Test
    public void importacaoRemoveRascunhoESkip() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa",
                "rotina normal\n  seg 08:00-12:00 estudo\nbloco estudo\n  dnd: alarmes\n");
        values.put("rotinas_rascunho", "rotina normal\n");
        values.put("rotinas_rascunho_em", 123L);
        values.put("rotinas_rascunho_falhou", true);
        values.put("rotinas_skip", "2026-10-26|...");
        values.put("rotinas_aviso_dnd", true);
        values.put("color_combo", 2);

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertTrue(preparado.containsKey("rotinas_ativa"));
        assertTrue(preparado.containsKey("color_combo"));
        assertNull(preparado.get("rotinas_rascunho"));
        assertNull(preparado.get("rotinas_rascunho_em"));
        assertNull(preparado.get("rotinas_rascunho_falhou"));
        assertNull(preparado.get("rotinas_skip"));
        assertNull(preparado.get("rotinas_aviso_dnd"));
    }

    @Test
    public void importacaoRejeitaTextoInvalido() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", "12:00-13:00 estudo\n");
        values.put("color_combo", 2);

        assertNull(PrefsBackup.prepararImportacao(values));
    }

    @Test
    public void importacaoNormalizaCota() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_cota_blocos",
                "estudo|2026-10-26|1\nsem pipe\nacademia|2026-10-27|2\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals("estudo|2026-10-26|1\nacademia|2026-10-27|2\n",
                preparado.get("rotinas_cota_blocos"));
    }

    @Test
    public void importacaoRemoveCotaVazia() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_cota_blocos", "linha malformada\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertNull(preparado.get("rotinas_cota_blocos"));
    }
}
