package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.Test;

/**
 * What is on right now. The two places that fail in silence are the boundary
 * minutes and the overlap: a block that ends one minute late keeps the phone
 * quiet during a meeting, and a block that cancels another's veto is worse than
 * no mode at all.
 */
public class RotinaEngineTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 10, 26);

    private static Agenda agenda(String texto) {
        return RotinaParser.parse(texto);
    }

    private static Estado estado(String texto, LocalDateTime agora) {
        return RotinaEngine.ativo(agenda(texto), agora, null);
    }

    private static LocalDateTime em(int dias, int hora, int minuto) {
        return SEGUNDA.plusDays(dias).atTime(hora, minuto);
    }

    private static Long millis(LocalDateTime quando) {
        return quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static String comEstudo(String entrada) {
        return "bloco estudo\n  dnd: alarmes\n  libera: telefone, notas\n"
                + "rotina normal\n  " + entrada + "\n";
    }

    @Test public void startIsInsideAndEndIsAlreadyOut() {
        String texto = comEstudo("seg 08:00-12:00 estudo");

        assertFalse(estado(texto, em(0, 7, 59)).ativo());
        assertTrue(estado(texto, em(0, 8, 0)).ativo());
        assertTrue(estado(texto, em(0, 11, 59)).ativo());
        assertFalse(estado(texto, em(0, 12, 0)).ativo());
    }

    @Test public void overnightTailIsActiveAfterMidnight() {
        String texto = comEstudo("seg 23:00-07:00 estudo");

        Estado segunda = estado(texto, em(0, 23, 0));
        Estado terca = estado(texto, em(1, 6, 59));

        assertTrue(segunda.ativo());
        assertTrue(terca.ativo());
        assertEquals(segunda.chave, terca.chave);
        assertFalse(estado(texto, em(1, 7, 0)).ativo());
    }

    @Test public void overnightEntryDoesNotRepeatOnTheWrongDay() {
        String texto = comEstudo("sab-dom 23:00-07:00 estudo");

        assertFalse(estado(texto, em(0, 7, 0)).ativo());
        assertFalse(estado(texto, em(0, 23, 0)).ativo());
        assertTrue(estado(texto, em(5, 23, 0)).ativo());
        assertTrue(estado(texto, em(7, 6, 59)).ativo());
    }

    @Test public void overlappingBlocksCombine() {
        String texto = "bloco estudo\n  dnd: alarmes\n  libera: telefone, notas\n"
                + "bloco academia\n  dnd: nada\n  libera: spotify\n  esconde: tiktok\n"
                + "rotina normal\n  seg 08:00-12:00 estudo\n  seg 11:00-13:00 academia\n";
        Estado meio = estado(texto, em(0, 11, 30));

        assertTrue(meio.ativo());
        assertEquals(2, meio.ativas.size());
        assertTrue(meio.nomesLiberados.contains("spotify"));
        assertTrue(meio.nomesEscondidos.contains("tiktok"));
    }

    @Test public void mostRestrictiveDndWins() {
        String texto = "bloco estudo\n  dnd: alarmes\nbloco academia\n  dnd: nada\n"
                + "rotina normal\n  seg 08:00-12:00 estudo\n  seg 11:00-13:00 academia\n";

        assertEquals(NivelDnd.NADA, estado(texto, em(0, 11, 30)).dnd);
    }

    @Test public void allowListsAndHiddenNamesUnite() {
        String texto = "bloco estudo\n  libera: telefone\nbloco academia\n  libera: notas\n"
                + "  esconde: instagram\n"
                + "rotina normal\n  seg 08:00-12:00 estudo\n  seg 11:00-13:00 academia\n";
        Estado meio = estado(texto, em(0, 11, 30));

        assertEquals(2, meio.nomesLiberados.size());
        assertEquals(1, meio.nomesEscondidos.size());
    }

    @Test public void principalIsTheEarliestActiveEntry() {
        String texto = "bloco academia\n  dnd: nada\nbloco estudo\n  dnd: alarmes\n"
                + "rotina normal\n  seg 11:00-13:00 academia\n  seg 08:00-12:00 estudo\n";

        assertEquals("estudo", estado(texto, em(0, 11, 30)).perfilPrincipal);
    }

    @Test public void skipMatchesOnlyTheSameCombination() {
        String texto = comEstudo("seg 12:00-18:00 estudo");
        Estado normal = estado(texto, em(0, 13, 0));
        Estado pulado = RotinaEngine.ativo(agenda(texto), em(0, 13, 0), normal.chave);

        assertTrue(pulado.pulado);
        assertFalse(pulado.ativo());
        assertEquals(1, pulado.ativas.size());
        assertEquals("estudo", pulado.perfilPrincipal);
    }

    @Test public void skipDoesNotLeakToTheNextOccurrence() {
        String texto = "bloco estudo\n  dnd: nada\nbloco academia\n  dnd: nada\n"
                + "rotina normal\n  seg 12:00-14:00 estudo\n  seg 17:00-18:00 academia\n";
        String manha = estado(texto, em(0, 13, 0)).chave;

        assertTrue(RotinaEngine.ativo(agenda(texto), em(0, 17, 30), manha).ativo());
    }

    @Test public void skipKeyCarriesTheStartDate() {
        String texto = comEstudo("seg 12:00-18:00 estudo");
        String chave = estado(texto, em(0, 13, 0)).chave;

        assertTrue(chave.contains("2026-10-26"));
        assertTrue(chave.contains("seg"));
        assertFalse(chave.equals(estado(texto, em(1, 13, 0)).chave));
    }

    @Test public void dayViewSplitsAtMidnight() {
        List<OcorrenciaDoDia> terca = RotinaEngine.visaoDoDia(
                agenda(comEstudo("seg 23:00-07:00 estudo")), SEGUNDA.plusDays(1));

        assertEquals(1, terca.size());
        OcorrenciaDoDia ocorrencia = terca.get(0);
        assertEquals(0, ocorrencia.inicioMin);
        assertEquals(7 * 60, ocorrencia.fimMin);
        assertTrue(ocorrencia.veioDeOntem);
        assertFalse(ocorrencia.continuaAmanha);
        assertEquals("00:00–07:00 estudo", ocorrencia.texto());
    }

    @Test public void dayViewMarksYesterdayTailAndTomorrowContinuation() {
        List<OcorrenciaDoDia> segunda = RotinaEngine.visaoDoDia(
                agenda(comEstudo("seg 23:00-07:00 estudo")), SEGUNDA);

        assertEquals(1, segunda.size());
        assertEquals(23 * 60, segunda.get(0).inicioMin);
        assertEquals(24 * 60, segunda.get(0).fimMin);
        assertFalse(segunda.get(0).veioDeOntem);
        assertTrue(segunda.get(0).continuaAmanha);
    }

    @Test public void dayViewSortsByStart() {
        String texto = "bloco estudo\n  dnd: nada\nbloco sono\n  dnd: nada\n"
                + "rotina normal\n  seg 22:00-23:00 sono\n  seg 08:00-09:00 estudo\n";
        List<OcorrenciaDoDia> dia = RotinaEngine.visaoDoDia(agenda(texto), SEGUNDA);

        assertEquals(2, dia.size());
        assertEquals(8 * 60, dia.get(0).inicioMin);
        assertEquals(22 * 60, dia.get(1).inicioMin);
    }

    @Test public void dayViewOfTheWrongDayIsEmpty() {
        assertTrue(RotinaEngine.visaoDoDia(agenda(comEstudo("seg 23:00-07:00 estudo")),
                SEGUNDA.plusDays(2)).isEmpty());
    }

    @Test public void nextBoundaryIsTheEarliestEndOrStart() {
        assertEquals(SEGUNDA.atTime(18, 0),
                RotinaEngine.proximaFronteira(agenda(comEstudo("seg 12:30-18:00 estudo")),
                        em(0, 13, 0)).quando);

        String texto = "bloco estudo\n  dnd: nada\nbloco sono\n  dnd: nada\n"
                + "rotina normal\n  seg 12:30-14:00 estudo\n  seg 23:00-07:00 sono\n";
        assertEquals(SEGUNDA.atTime(23, 0),
                RotinaEngine.proximaFronteira(agenda(texto), em(0, 15, 0)).quando);
    }

    @Test public void nextBoundaryOfOvernightEntryIsItsEnd() {
        Agenda agenda = agenda(comEstudo("seg 23:00-07:00 estudo"));

        assertEquals(SEGUNDA.atTime(23, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 22, 0)).quando);
        assertEquals(SEGUNDA.plusDays(1).atTime(7, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 23, 30)).quando);
    }

    @Test public void nextBoundaryLooksAheadEightDays() {
        Agenda agenda = agenda(comEstudo("dom 08:00-09:00 estudo"));

        assertEquals(SEGUNDA.plusDays(6).atTime(8, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 10, 0)).quando);
    }

    @Test public void nextBoundaryIsStrictlyFuture() {
        Agenda agenda = agenda(comEstudo("seg 12:00-13:00 estudo"));

        assertEquals(SEGUNDA.plusWeeks(1).atTime(12, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 13, 0)).quando);
    }

    @Test public void emptyAgendaHasNoBoundary() {
        assertNull(RotinaEngine.proximaFronteira(agenda(""), em(0, 13, 0)));
        assertNull(estado("", em(0, 13, 0)).proxima);
        assertFalse(estado("", em(0, 13, 0)).ativo());
        assertNull(estado("", em(0, 13, 0)).perfilPrincipal);
    }

    @Test public void allDayEntryEndsAtTheNextMidnight() {
        Agenda agenda = agenda(comEstudo("00:00-24:00 estudo"));

        assertEquals(SEGUNDA.plusDays(1).atTime(0, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 10, 0)).quando);
    }

    @Test public void draftMidnightComesBeforeTheNextBlock() {
        Agenda agenda = agenda(comEstudo("seg 08:00-12:00 estudo"));
        LocalDateTime meiaNoite = SEGUNDA.plusDays(1).atStartOfDay();

        assertEquals(meiaNoite,
                RotinaEngine.proximaFronteira(agenda, em(0, 23, 0), millis(meiaNoite)));
    }

    @Test public void blockBoundaryWinsWhenItComesFirst() {
        Agenda agenda = agenda(comEstudo("seg 08:00-12:00 estudo"));
        LocalDateTime meiaNoite = SEGUNDA.plusDays(1).atStartOfDay();

        // The block starts before the next midnight, so it is the one that must
        // wake the phone; the draft waits its turn.
        assertEquals(SEGUNDA.atTime(8, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 7, 0), millis(meiaNoite)));
    }

    @Test public void draftMidnightBeatsOvernightEnd() {
        Agenda agenda = agenda(comEstudo("seg 23:00-07:00 estudo"));
        LocalDateTime meiaNoite = SEGUNDA.plusDays(1).atStartOfDay();

        assertEquals(meiaNoite,
                RotinaEngine.proximaFronteira(agenda, em(0, 23, 30), millis(meiaNoite)));
    }

    @Test public void pastDraftIsIgnored() {
        Agenda agenda = agenda(comEstudo("seg 12:00-18:00 estudo"));

        assertEquals(SEGUNDA.atTime(18, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 13, 0),
                        millis(em(0, 12, 30))));
    }

    @Test public void noBoundaryAndNoDraftIsNull() {
        assertNull(RotinaEngine.proximaFronteira(agenda(""), em(0, 13, 0), null));
    }

    @Test public void draftAfterTheLastBoundaryStillSchedules() {
        LocalDateTime meiaNoite = SEGUNDA.plusDays(1).atStartOfDay();

        assertEquals(meiaNoite, RotinaEngine.proximaFronteira(agenda(""),
                em(0, 13, 0), millis(meiaNoite)));
    }

    private static String comPausa(String normal, String pausa) {
        return "bloco estudo\n  dnd: alarmes\n"
                + "bloco livre\n  dnd: alarmes\n  libera: telefone\n"
                + "rotina normal\n  " + normal + "\n"
                + "rotina pausa\n  " + pausa + "\n";
    }

    private static Pausa pausaTerQua() {
        return Pausa.ler("2026-10-27", "2026-10-28", 0, 0);
    }

    @Test public void pausaTrocaARotinaEfetiva() {
        Agenda agenda = agenda(comPausa("seg 23:00-07:00 estudo", "seg-dom 00:00-23:59 livre"));

        Estado segunda = RotinaEngine.ativo(agenda, em(0, 23, 0), null, pausaTerQua());
        assertEquals("estudo", segunda.perfilPrincipal);

        Estado terca = RotinaEngine.ativo(agenda, em(1, 0, 30), null, pausaTerQua());
        assertEquals("livre", terca.perfilPrincipal);
    }

    @Test public void pausaVaziaNaoLigaNada() {
        Agenda vazia = agenda("bloco livre\n  dnd: nao mexer\n"
                + "rotina normal\n  seg 23:00-07:00 estudo\n"
                + "rotina pausa\n");
        Estado terca = RotinaEngine.ativo(vazia, em(1, 0, 30), null, pausaTerQua());

        assertFalse(terca.ativo());
    }

    @Test public void fronteiraIncluiInicioDaPausa() {
        Agenda agenda = agenda(comPausa("seg 23:00-07:00 estudo", "seg-dom 00:00-23:59 livre"));

        assertEquals(SEGUNDA.plusDays(1).atStartOfDay(),
                RotinaEngine.proximaFronteira(agenda, em(0, 23, 30), null, pausaTerQua()));
    }

    @Test public void pausaAtivaAgendaSuasFronteiras() {
        Agenda agenda = agenda("bloco estudo\n  dnd: alarmes\n"
                + "bloco livre\n  dnd: prioridade\n"
                + "rotina normal\n  seg 00:00-23:59 estudo\n"
                + "rotina pausa\n  seg 08:00-12:00 livre\n");
        Pausa pausa = Pausa.ler("2026-10-26", "2026-10-26", 0, 0);

        assertEquals(SEGUNDA.atTime(8, 0),
                RotinaEngine.proximaFronteira(agenda, em(0, 7, 0), null, pausa));
    }

    // ------------------------------------------------------- Task 3: ajustes

    private static Ajustes.Entrada foto(String dias, String horas, String perfil,
                                        String assinatura) {
        String[] partes = horas.split("-");
        return new Ajustes.Entrada(Dias.deTexto(dias),
                Minutos.deTexto(partes[0], false), Minutos.deTexto(partes[1], true),
                perfil, assinatura);
    }

    private static String assinaturaDe(Agenda agenda, String bloco) {
        return agenda.perfil(bloco).assinatura();
    }

    private static Ajustes ajusteQuarta(String texto) {
        Agenda base = agenda(texto);
        return Ajustes.vazio().comAjuste(SEGUNDA.plusDays(2),
                java.util.Collections.singletonList(foto("qua", "08:00-12:00",
                        "estudo", assinaturaDe(base, "estudo"))));
    }

    @Test public void ajusteUsaFotoCongelada() {
        String viva = comEstudo("seg-sex 08:00-12:00 estudo");
        Agenda reescrita = agenda("bloco estudo\n  dnd: prioridade\n"
                + "rotina normal\n  seg-sex 08:00-12:00 estudo\n");
        // The snapshot froze total silence with spotify allowed; the live text
        // asks for alarms with telefone, and the rewrite for priority.
        Ajustes.Entrada foto = foto("qua", "08:00-12:00", "estudo", "NADA|spotify|");
        Ajustes ajustes = Ajustes.vazio().comAjuste(SEGUNDA.plusDays(2),
                java.util.Collections.singletonList(foto));

        Estado comViva = RotinaEngine.ativo(agenda(viva), em(2, 10, 0), null,
                Pausa.nenhuma(), ajustes);
        Estado comReescrita = RotinaEngine.ativo(reescrita, em(2, 10, 0), null,
                Pausa.nenhuma(), ajustes);

        assertEquals(NivelDnd.NADA, comViva.dnd);
        assertEquals(NivelDnd.NADA, comReescrita.dnd);
        assertEquals("estudo", comViva.perfilPrincipal);
        assertTrue(comViva.nomesLiberados.contains("spotify"));
        assertFalse(comViva.nomesLiberados.contains("telefone"));
    }

    @Test public void ajusteForaDaDataNaoVale() {
        Ajustes ajustes = ajusteQuarta(comEstudo("seg-sex 08:00-12:00 estudo"));

        Estado quinta = RotinaEngine.ativo(agenda(comEstudo("seg-sex 08:00-12:00 estudo")),
                em(3, 10, 0), null, Pausa.nenhuma(), ajustes);

        assertEquals(NivelDnd.ALARMES, quinta.dnd);
    }

    @Test public void trocaMoveDiaComCauda() {
        String texto = comEstudo("seg 23:00-07:00 estudo");
        Ajustes troca = Ajustes.vazio().comTroca(SEGUNDA, SEGUNDA.plusDays(2));

        // Wednesday now runs Monday's night; the tail reaches Thursday dawn.
        assertTrue(RotinaEngine.ativo(agenda(texto), em(2, 23, 30), null,
                Pausa.nenhuma(), troca).ativo());
        assertTrue(RotinaEngine.ativo(agenda(texto), em(3, 0, 30), null,
                Pausa.nenhuma(), troca).ativo());
        // And Monday's night is gone from Monday: Tuesday dawn stays quiet.
        assertFalse(RotinaEngine.ativo(agenda(texto), em(0, 23, 30), null,
                Pausa.nenhuma(), troca).ativo());
        assertFalse(RotinaEngine.ativo(agenda(texto), em(1, 0, 30), null,
                Pausa.nenhuma(), troca).ativo());
        // A one-time swap: next Monday is the normal night again.
        assertTrue(RotinaEngine.ativo(agenda(texto), em(7, 23, 30), null,
                Pausa.nenhuma(), troca).ativo());
    }

    @Test public void fronteiraAcordaNaMeiaNoiteDoAjuste() {
        Agenda agenda = agenda("bloco estudo\n  dnd: alarmes\n  libera: telefone\n"
                + "rotina normal\n");
        Ajustes ajustes = ajusteQuarta(comEstudo("seg-sex 08:00-12:00 estudo"));

        assertEquals(SEGUNDA.plusDays(2).atStartOfDay(),
                RotinaEngine.proximaFronteira(agenda, em(1, 12, 0), null,
                        Pausa.nenhuma(), ajustes));
    }

    @Test public void pausaVenceAjusteNaMesmaData() {
        String texto = comPausa("seg-dom 08:00-12:00 estudo", "seg-dom 08:00-12:00 livre");
        Ajustes ajustes = ajusteQuarta(comEstudo("seg-dom 08:00-12:00 estudo"));

        Estado quarta = RotinaEngine.ativo(agenda(texto), em(2, 10, 0), null,
                pausaTerQua(), ajustes);

        assertEquals("livre", quarta.perfilPrincipal);
    }

    @Test public void pularValePorCimaDoAjuste() {
        String texto = comEstudo("seg-sex 08:00-12:00 estudo");
        Ajustes ajustes = ajusteQuarta(texto);
        Estado semPulo = RotinaEngine.ativo(agenda(texto), em(2, 10, 0), null,
                Pausa.nenhuma(), ajustes);

        Estado pulado = RotinaEngine.ativo(agenda(texto), em(2, 10, 0),
                semPulo.chave, Pausa.nenhuma(), ajustes);

        assertTrue(semPulo.ativo());
        assertFalse(pulado.ativo());
        assertTrue(pulado.pulado);
    }

    @Test public void visaoDoDiaMostraAjuste() {
        String texto = comEstudo("seg-sex 08:00-12:00 estudo");
        Ajustes ajustes = ajusteQuarta(texto);

        List<OcorrenciaDoDia> quarta = RotinaEngine.visaoDoDia(agenda(texto),
                SEGUNDA.plusDays(2), Pausa.nenhuma(), ajustes);

        assertEquals(1, quarta.size());
        assertEquals("estudo", quarta.get(0).rotina.perfil);
        assertEquals(8 * 60, quarta.get(0).inicioMin);
    }

    @Test public void visaoDoDiaTrocaMostraDiaTrocado() {
        String texto = comEstudo("sex 15:00-16:00 estudo");
        Ajustes troca = Ajustes.vazio().comTroca(SEGUNDA.plusDays(2), SEGUNDA.plusDays(4));

        List<OcorrenciaDoDia> quarta = RotinaEngine.visaoDoDia(agenda(texto),
                SEGUNDA.plusDays(2), Pausa.nenhuma(), troca);
        List<OcorrenciaDoDia> sexta = RotinaEngine.visaoDoDia(agenda(texto),
                SEGUNDA.plusDays(4), Pausa.nenhuma(), troca);

        assertEquals(1, quarta.size());
        assertEquals(15 * 60, quarta.get(0).inicioMin);
        assertTrue(sexta.isEmpty());
    }
}
