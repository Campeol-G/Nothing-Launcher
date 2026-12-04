package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Day adjustments (frozen snapshots) and day swaps (live date pairs). */
public class AjustesTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 30);

    private static Ajustes.Entrada entrada(String dias, String horas, String perfil) {
        String[] partes = horas.split("-");
        return new Ajustes.Entrada(Dias.deTexto(dias),
                Minutos.deTexto(partes[0], false), Minutos.deTexto(partes[1], true),
                perfil, "ALARMES||");
    }

    private static List<Ajustes.Entrada> entradas(Ajustes.Entrada... itens) {
        return Arrays.asList(itens);
    }

    @Test public void vazioNaoTemNada() {
        Ajustes ajustes = Ajustes.vazio();

        assertTrue(ajustes.todosAjustes().isEmpty());
        assertTrue(ajustes.todasTrocas().isEmpty());
        assertNull(ajustes.ajustePara(HOJE));
        assertNull(ajustes.trocaPara(HOJE));
        assertEquals("", ajustes.serializar());
    }

    @Test public void ajusteIdaEVolta() {
        LocalDate data = HOJE.plusDays(2);
        List<Ajustes.Entrada> lista = entradas(entrada("seg-sex", "08:00-12:00", "estudo"));

        assertNull(Ajustes.validarAjuste(data, lista, HOJE, Pausa.nenhuma(), Ajustes.vazio()));

        Ajustes ajustes = Ajustes.vazio().comAjuste(data, lista);

        assertTrue(ajustes.temPara(data));
        assertEquals(1, ajustes.ajustePara(data).entradas.size());
        assertEquals("estudo", ajustes.ajustePara(data).entradas.get(0).perfil);

        Ajustes volta = Ajustes.parse(ajustes.serializar());
        assertTrue(volta.temPara(data));
        assertEquals("08:00-12:00",
                Minutos.texto(volta.ajustePara(data).entradas.get(0).inicioMin) + "-"
                        + Minutos.texto(volta.ajustePara(data).entradas.get(0).fimMin));
    }

    @Test public void trocaIdaEVolta() {
        LocalDate a = HOJE.plusDays(1);
        LocalDate b = HOJE.plusDays(3);

        assertNull(Ajustes.validarTroca(a, b, HOJE, Pausa.nenhuma(), Ajustes.vazio()));

        Ajustes ajustes = Ajustes.vazio().comTroca(a, b);

        assertEquals(b, ajustes.trocaPara(a));
        assertEquals(a, ajustes.trocaPara(b));

        Ajustes volta = Ajustes.parse(ajustes.serializar());
        assertEquals(b, volta.trocaPara(a));
        assertEquals(a, volta.trocaPara(b));
    }

    @Test public void ajusteVazioEhRejeitado() {
        String erro = Ajustes.validarAjuste(HOJE.plusDays(1),
                Collections.emptyList(), HOJE, Pausa.nenhuma(), Ajustes.vazio());

        assertNotNull(erro);
    }

    @Test public void passadoEhRejeitado() {
        List<Ajustes.Entrada> lista = entradas(entrada("seg", "08:00-12:00", "estudo"));

        assertNotNull(Ajustes.validarAjuste(HOJE.minusDays(1), lista,
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
        assertNotNull(Ajustes.validarTroca(HOJE.minusDays(1), HOJE.plusDays(1),
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
        // Today itself is allowed: it applies right after confirmation.
        assertNull(Ajustes.validarAjuste(HOJE, lista, HOJE, Pausa.nenhuma(), Ajustes.vazio()));
    }

    @Test public void longeDemaisEhRejeitado() {
        List<Ajustes.Entrada> lista = entradas(entrada("seg", "08:00-12:00", "estudo"));

        assertNull(Ajustes.validarAjuste(HOJE.plusDays(30), lista,
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
        assertNotNull(Ajustes.validarAjuste(HOJE.plusDays(31), lista,
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
        assertNotNull(Ajustes.validarTroca(HOJE, HOJE.plusDays(31),
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
    }

    @Test public void trocaComDatasIguaisEhRejeitada() {
        assertNotNull(Ajustes.validarTroca(HOJE.plusDays(1), HOJE.plusDays(1),
                HOJE, Pausa.nenhuma(), Ajustes.vazio()));
    }

    @Test public void segundoAjusteNaMesmaDataEhRejeitado() {
        LocalDate data = HOJE.plusDays(2);
        List<Ajustes.Entrada> lista = entradas(entrada("seg", "08:00-12:00", "estudo"));
        Ajustes atuais = Ajustes.vazio().comAjuste(data, lista);

        assertNotNull(Ajustes.validarAjuste(data, lista, HOJE, Pausa.nenhuma(), atuais));
        assertNotNull(Ajustes.validarTroca(data, HOJE.plusDays(4),
                HOJE, Pausa.nenhuma(), atuais));
    }

    @Test public void trocaEncadeadaEhRejeitada() {
        Ajustes atuais = Ajustes.vazio().comTroca(HOJE.plusDays(1), HOJE.plusDays(2));

        assertNotNull(Ajustes.validarTroca(HOJE.plusDays(2), HOJE.plusDays(3),
                HOJE, Pausa.nenhuma(), atuais));
        assertNotNull(Ajustes.validarAjuste(HOJE.plusDays(1),
                entradas(entrada("seg", "08:00-12:00", "estudo")),
                HOJE, Pausa.nenhuma(), atuais));
    }

    @Test public void dentroDaPausaEhRejeitado() {
        Pausa pausa = Pausa.nova(HOJE.plusDays(5), HOJE.plusDays(9));
        List<Ajustes.Entrada> lista = entradas(entrada("seg", "08:00-12:00", "estudo"));

        assertNotNull(Ajustes.validarAjuste(HOJE.plusDays(6), lista,
                HOJE, pausa, Ajustes.vazio()));
        assertNotNull(Ajustes.validarTroca(HOJE.plusDays(6), HOJE.plusDays(12),
                HOJE, pausa, Ajustes.vazio()));
        assertNull(Ajustes.validarAjuste(HOJE.plusDays(12), lista,
                HOJE, pausa, Ajustes.vazio()));
    }

    @Test public void trocaComCaudaNaPausaEhRejeitada() {
        // A swap also owns the dawn after each date: the tail it moves still
        // spills past midnight, so the pause must not reach it either.
        LocalDate a = LocalDate.of(2026, 11, 5);
        LocalDate b = LocalDate.of(2026, 11, 10);
        Pausa pausa = Pausa.nova(LocalDate.of(2026, 11, 6), LocalDate.of(2026, 11, 7));

        String erro = Ajustes.validarTroca(a, b, HOJE, pausa, Ajustes.vazio());

        assertEquals("Those dates must stay outside the planned pause.", erro);
    }

    @Test public void trocaComCaudaForaDaPausaPassa() {
        LocalDate a = LocalDate.of(2026, 11, 8);
        LocalDate b = LocalDate.of(2026, 11, 13);
        Pausa pausa = Pausa.nova(LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 12));

        assertNull(Ajustes.validarTroca(a, b, HOJE, pausa, Ajustes.vazio()));
    }

    @Test public void swapVazioNosDoisDiasEhRejeitado() {
        LocalDate a = HOJE.plusDays(2);
        LocalDate b = HOJE.plusDays(4);

        String erro = Ajustes.validarTrocaComVisao(a, b, HOJE, Pausa.nenhuma(),
                Ajustes.vazio(), false, false);

        assertEquals("Both days are empty — nothing to swap.", erro);
        // One day with entries is enough: there is something to move.
        assertNull(Ajustes.validarTrocaComVisao(a, b, HOJE, Pausa.nenhuma(),
                Ajustes.vazio(), true, false));
    }

    @Test public void linhaMalformadaCaiForaERestoFica() {
        LocalDate data = HOJE.plusDays(2);
        String texto = "A|" + data + "|seg|08:00-12:00|estudo|ALARMES\\|\\|\n"
                + "A|data ruim|x\n"
                + "T|" + HOJE.plusDays(3) + "|" + HOJE.plusDays(4) + "\n"
                + "T|só-uma-data\n"
                + "lixo sem prefixo\n";

        Ajustes ajustes = Ajustes.parse(texto);

        assertTrue(ajustes.temPara(data));
        assertEquals(HOJE.plusDays(4), ajustes.trocaPara(HOJE.plusDays(3)));
        assertEquals(1, ajustes.todasTrocas().size());
    }

    @Test public void pontoEVirgulaSobrevive() {
        LocalDate data = HOJE.plusDays(2);
        Ajustes.Entrada estranha = new Ajustes.Entrada(Dias.deTexto("seg"),
                Minutos.deTexto("08:00", false), Minutos.deTexto("12:00", true),
                "estudo;noite", "ALARMES||");
        Ajustes volta = Ajustes.parse(
                Ajustes.vazio().comAjuste(data, entradas(estranha)).serializar());

        assertTrue(volta.temPara(data));
        assertEquals("estudo;noite", volta.ajustePara(data).entradas.get(0).perfil);
    }

    @Test public void snapshotCongelaAsRegras() {
        // The engine reads the frozen signature, not the live block: a later
        // rewrite of the normal routine cannot change this adjustment.
        LocalDate data = HOJE.plusDays(2);
        Ajustes.Entrada fria = new Ajustes.Entrada(Dias.deTexto("seg"),
                Minutos.deTexto("08:00", false), Minutos.deTexto("12:00", true),
                "estudo", "PRIORIDADE|telefone|");
        Ajustes ajustes = Ajustes.parse(
                Ajustes.vazio().comAjuste(data, entradas(fria)).serializar());

        assertEquals("PRIORIDADE|telefone|",
                ajustes.ajustePara(data).entradas.get(0).assinatura);
    }

    @Test public void temEntreAchaDataCoberta() {
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(HOJE.plusDays(6), entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comTroca(HOJE.plusDays(10), HOJE.plusDays(12));

        assertTrue(ajustes.temEntre(HOJE.plusDays(5), HOJE.plusDays(7)));
        assertTrue(ajustes.temEntre(HOJE.plusDays(11), HOJE.plusDays(11)));
        assertFalse(ajustes.temEntre(HOJE.plusDays(8), HOJE.plusDays(9)));
        assertFalse(Ajustes.vazio().temEntre(HOJE, HOJE.plusDays(30)));
    }

    @Test public void ajusteSoCobreAPropriaData() {
        // Snapshots never spill past midnight, so a pause starting the next
        // dawn does not touch them — unlike a swap, whose tail travels.
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(HOJE.plusDays(4), entradas(entrada("seg", "08:00-12:00", "estudo")));

        assertFalse(ajustes.temEntre(HOJE.plusDays(5), HOJE.plusDays(9)));

        Pausa pausa = Pausa.nova(HOJE.plusDays(5), HOJE.plusDays(9));
        Ajustes limpos = ajustes.semInvalidos(HOJE, pausa);

        assertNotNull(limpos.ajustePara(HOJE.plusDays(4)));
    }

    @Test public void semExpiradosLimpaPassadoEMantemCaudaDeAmanha() {
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(HOJE.minusDays(2), entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comAjuste(HOJE.minusDays(1), entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comAjuste(HOJE, entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comTroca(HOJE.minusDays(3), HOJE.minusDays(2))
                .comTroca(HOJE.minusDays(2), HOJE.minusDays(1));

        Ajustes limpos = ajustes.semExpirados(HOJE);

        // Yesterday's adjustment still owns tonight's tail; older ones are gone.
        assertNull(limpos.ajustePara(HOJE.minusDays(2)));
        assertNotNull(limpos.ajustePara(HOJE.minusDays(1)));
        assertNotNull(limpos.ajustePara(HOJE));
        // A swap lives until the dawn after its later date.
        assertNotNull(limpos.trocaPara(HOJE.minusDays(1)));
        assertNotNull(limpos.trocaPara(HOJE.minusDays(2)));
        assertNull(limpos.trocaPara(HOJE.minusDays(3)));
    }

    @Test public void semInvalidosTiraExpiradoECobertoPelaPausa() {
        Pausa pausa = Pausa.nova(HOJE.plusDays(5), HOJE.plusDays(9));
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(HOJE.minusDays(2), entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comAjuste(HOJE.plusDays(6), entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comTroca(HOJE.plusDays(2), HOJE.plusDays(7));

        Ajustes limpos = ajustes.semInvalidos(HOJE, pausa);

        assertNull(limpos.ajustePara(HOJE.minusDays(2)));
        assertNull(limpos.ajustePara(HOJE.plusDays(6)));
        assertNull(limpos.trocaPara(HOJE.plusDays(2)));
    }

    @Test public void semDataRemoveAjusteOuTroca() {
        LocalDate data = HOJE.plusDays(2);
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(data, entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comTroca(HOJE.plusDays(4), HOJE.plusDays(5));

        Ajustes semAjuste = ajustes.semData(data);
        assertNull(semAjuste.ajustePara(data));
        assertNotNull(semAjuste.trocaPara(HOJE.plusDays(4)));

        Ajustes semTroca = ajustes.semData(HOJE.plusDays(5));
        assertNull(semTroca.trocaPara(HOJE.plusDays(4)));
        assertNotNull(semTroca.ajustePara(data));
    }

    @Test public void semConflitosTiraSwapSobreAjuste() {
        LocalDate data = HOJE.plusDays(2);
        Ajustes ajustes = Ajustes.vazio()
                .comAjuste(data, entradas(entrada("seg", "08:00-12:00", "estudo")))
                .comTroca(data, HOJE.plusDays(5));

        Ajustes limpos = ajustes.semConflitos();

        assertNotNull(limpos.ajustePara(data));
        assertNull(limpos.trocaPara(data));
        assertNull(limpos.trocaPara(HOJE.plusDays(5)));
    }

    private static java.util.Map<String, Perfil> perfis() {
        Perfil estudo = new Perfil("estudo", NivelDnd.ALARMES,
                java.util.Collections.singletonList("telefone"),
                java.util.Collections.emptyList());
        java.util.Map<String, Perfil> mapa = new java.util.LinkedHashMap<>();
        mapa.put("estudo", estudo);
        return mapa;
    }

    @Test public void diaEditadoLeLinhasValidas() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Arrays.asList("08:00-12:00 estudo", "", "  14:00-18:00 estudo  "),
                HOJE, perfis());

        assertNull(dia.erro);
        assertEquals(2, dia.entradas.size());
        assertEquals("estudo", dia.entradas.get(0).perfil);
        assertEquals(8 * 60, dia.entradas.get(0).inicioMin);
        assertEquals(java.util.EnumSet.of(HOJE.getDayOfWeek()),
                dia.entradas.get(0).dias);
        assertEquals("ALARMES|telefone|", dia.entradas.get(0).assinatura);
    }

    @Test public void diaEditadoRecusaLinhaSemHora() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Collections.singletonList("estudo"), HOJE, perfis());

        assertNotNull(dia.erro);
        assertTrue(dia.entradas.isEmpty());
    }

    @Test public void diaEditadoRecusaHoraInvalida() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Collections.singletonList("08:00-08:00 estudo"), HOJE, perfis());

        assertNotNull(dia.erro);
    }

    @Test public void diaEditadoRecusaMadrugada() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Collections.singletonList("23:00-07:00 estudo"), HOJE, perfis());

        assertNotNull(dia.erro);
    }

    @Test public void diaEditadoRecusaBlocoDesconhecido() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Collections.singletonList("08:00-12:00 academia"), HOJE, perfis());

        assertNotNull(dia.erro);
        assertTrue(dia.erro.contains("academia"));
    }

    @Test public void diaEditadoVazioNaoEhErro() {
        Ajustes.DiaEditado dia = Ajustes.parseDia(
                java.util.Arrays.asList("", "   "), HOJE, perfis());

        assertNull(dia.erro);
        assertTrue(dia.entradas.isEmpty());
    }
}
