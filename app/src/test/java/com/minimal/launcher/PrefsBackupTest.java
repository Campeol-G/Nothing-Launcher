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

    private static String textoPausaDiferente() {
        return "bloco estudo\n  dnd: alarmes\n"
                + "bloco livre\n  dnd: prioridade\n"
                + "rotina normal\n  seg 08:00-12:00 estudo\n"
                + "rotina pausa\n  seg 08:00-12:00 livre\n";
    }

    private static Map<String, Object> comPausaValida() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_pausa_inicio", "2026-11-02");
        values.put("rotinas_pausa_fim", "2026-11-06");
        values.put("rotinas_pausa_extensoes", 1);
        values.put("rotinas_pausa_edicoes", 0);
        return values;
    }

    @Test
    public void importacaoMantemPausaValida() {
        Map<String, Object> preparado = PrefsBackup.prepararImportacao(comPausaValida());

        assertNotNull(preparado);
        assertEquals("2026-11-02", preparado.get("rotinas_pausa_inicio"));
        assertEquals("2026-11-06", preparado.get("rotinas_pausa_fim"));
        assertEquals(1, preparado.get("rotinas_pausa_extensoes"));
        assertEquals(0, preparado.get("rotinas_pausa_edicoes"));
        assertEquals(textoPausaDiferente(), preparado.get("rotinas_ativa"));
    }

    @Test
    public void importacaoRejeitaPausaIgual() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa",
                "bloco estudo\n  dnd: alarmes\n"
                        + "rotina normal\n  seg 08:00-12:00 estudo\n"
                        + "rotina pausa\n  seg 08:00-12:00 estudo\n");
        values.put("rotinas_pausa_inicio", "2026-11-02");
        values.put("rotinas_pausa_fim", "2026-11-06");

        assertNull(PrefsBackup.prepararImportacao(values));
    }

    @Test
    public void importacaoRejeitaPausaAcimaDe45() {
        Map<String, Object> values = comPausaValida();
        values.put("rotinas_pausa_fim", "2026-12-18");

        assertNull(PrefsBackup.prepararImportacao(values));
    }

    @Test
    public void importacaoDescartaPausaComDataRuim() {
        Map<String, Object> values = comPausaValida();
        values.put("rotinas_pausa_fim", "32-13-2026");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(textoPausaDiferente(), preparado.get("rotinas_ativa"));
        assertNull(preparado.get("rotinas_pausa_inicio"));
        assertNull(preparado.get("rotinas_pausa_fim"));
        assertNull(preparado.get("rotinas_pausa_extensoes"));
        assertNull(preparado.get("rotinas_pausa_edicoes"));
    }

    private static String ajustePara(java.time.LocalDate data) {
        return "A|" + data + "|seg|08:00-12:00|estudo|ALARMES\\|telefone\\|\n";
    }

    @Test
    public void importacaoMantemAjustesValidos() {
        java.time.LocalDate futuro = java.time.LocalDate.now().plusDays(10);
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_ajustes", ajustePara(futuro));

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(ajustePara(futuro), preparado.get("rotinas_ajustes"));
    }

    @Test
    public void importacaoDescartaAjusteMalformado() {
        java.time.LocalDate futuro = java.time.LocalDate.now().plusDays(10);
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_ajustes",
                ajustePara(futuro) + "A|data ruim|x\n" + "lixo sem prefixo\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(ajustePara(futuro), preparado.get("rotinas_ajustes"));
    }

    @Test
    public void importacaoDescartaAjusteExpirado() {
        java.time.LocalDate ontem = java.time.LocalDate.now().minusDays(3);
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_ajustes", ajustePara(ontem));

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertNull(preparado.get("rotinas_ajustes"));
    }

    @Test
    public void importacaoDescartaSwapSobreAjuste() {
        java.time.LocalDate data = java.time.LocalDate.now().plusDays(10);
        java.time.LocalDate outra = java.time.LocalDate.now().plusDays(12);
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_ajustes",
                ajustePara(data) + "T|" + data + "|" + outra + "\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(ajustePara(data), preparado.get("rotinas_ajustes"));
    }

    @Test
    public void importacaoDescartaAjusteNaPausa() {        java.time.LocalDate hoje = java.time.LocalDate.now();
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_ativa", textoPausaDiferente());
        values.put("rotinas_pausa_inicio", hoje.plusDays(5).toString());
        values.put("rotinas_pausa_fim", hoje.plusDays(9).toString());
        values.put("rotinas_ajustes",
                ajustePara(hoje.plusDays(6)) + ajustePara(hoje.plusDays(12)));

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals(hoje.plusDays(5).toString(),
                preparado.get("rotinas_pausa_inicio"));
        assertEquals(ajustePara(hoje.plusDays(12)),
                preparado.get("rotinas_ajustes"));
    }

    @Test
    public void importacaoNormalizaCotaRotinas() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_cota_rotinas",
                "2026-10-26|1\nsem pipe\n2026-10-27|2\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertEquals("2026-10-26|1\n2026-10-27|2\n",
                preparado.get("rotinas_cota_rotinas"));
    }

    @Test
    public void importacaoRemoveCotaRotinasVazia() {
        Map<String, Object> values = new HashMap<>();
        values.put("rotinas_cota_rotinas", "linha malformada\n");

        Map<String, Object> preparado = PrefsBackup.prepararImportacao(values);

        assertNotNull(preparado);
        assertNull(preparado.get("rotinas_cota_rotinas"));
    }
}
