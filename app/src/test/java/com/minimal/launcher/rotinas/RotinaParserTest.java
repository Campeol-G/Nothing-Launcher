package com.minimal.launcher.rotinas;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.EnumSet;

import org.junit.Test;

/**
 * The text format, line by line: what it accepts, what it refuses, and which
 * line it blames. A parser that guesses would turn a typo into a whole day of
 * the wrong mode.
 */
public class RotinaParserTest {

    private static Agenda parse(String texto) {
        return RotinaParser.parse(texto);
    }

    private static void semErros(Agenda agenda) {
        assertTrue(agenda.erros().toString(), agenda.erros().isEmpty());
    }

    private static void erroNaLinha(Agenda agenda, int linha, String trecho) {
        assertFalse(agenda.erros().isEmpty());
        String primeiro = agenda.erros().get(0);
        assertTrue(primeiro, primeiro.startsWith("line " + linha + ":"));
        assertTrue(primeiro, primeiro.contains(trecho));
    }

    private static String comBloco(String entrada) {
        return "bloco estudo\n  dnd: alarmes\n  libera: telefone\n\nrotina normal\n  " + entrada + "\n";
    }

    @Test public void readsBlocksAndBothRoutines() {
        Agenda agenda = parse(
                "# comentário\n"
                        + "bloco estudo\n"
                        + "  dnd: alarmes\n"
                        + "  esconde: instagram, tiktok\n"
                        + "\n"
                        + "rotina normal\n"
                        + "  seg-sex 08:00-12:00 estudo\n"
                        + "  sab-dom 23:00-07:00 sono\n"
                        + "\n"
                        + "rotina pausa\n"
                        + "  seg-dom 00:00-23:59 livre\n"
                        + "\n"
                        + "bloco sono\n"
                        + "  dnd: nada\n"
                        + "bloco livre\n"
                        + "  libera: telefone\n");

        semErros(agenda);
        assertEquals(3, agenda.perfis().size());
        assertEquals(NivelDnd.ALARMES, agenda.perfil("estudo").dnd);
        assertEquals(2, agenda.perfil("estudo").esconde.size());
        assertEquals(2, agenda.normal().size());
        assertEquals(1, agenda.pausa().size());
        assertEquals("livre", agenda.pausa().get(0).perfil);
    }

    @Test public void acceptsDayRangeListAndMix() {
        Agenda agenda = parse("bloco estudo\n  dnd: nada\n"
                + "rotina normal\n"
                + "  seg-sex 08:00-09:00 estudo\n"
                + "  seg,qua,sex 09:00-10:00 estudo\n"
                + "  seg-qua,sex 10:00-11:00 estudo\n");

        semErros(agenda);
        assertEquals(3, agenda.normal().size());
        assertEquals(EnumSet.range(MONDAY, FRIDAY), agenda.normal().get(0).dias);
        assertEquals(EnumSet.of(MONDAY, WEDNESDAY, FRIDAY), agenda.normal().get(1).dias);
        assertEquals(EnumSet.of(MONDAY, TUESDAY, WEDNESDAY, FRIDAY), agenda.normal().get(2).dias);
    }

    @Test public void noDaysMeansEveryDay() {
        Agenda agenda = parse(comBloco("08:00-12:00 estudo\n"));

        semErros(agenda);
        assertEquals(Dias.TODOS, agenda.normal().get(0).dias);
    }

    @Test public void readsOvernightEntry() {
        Agenda agenda = parse(comBloco("sab-dom 23:00-07:00 estudo\n"));

        semErros(agenda);
        Rotina rotina = agenda.normal().get(0);
        assertEquals(23 * 60, rotina.inicioMin);
        assertEquals(7 * 60, rotina.fimMin);
        assertEquals(EnumSet.of(SATURDAY, SUNDAY), rotina.dias);
        assertTrue(rotina.ativaEm(LocalDate.of(2026, 11, 1).atTime(23, 30)));
        assertTrue(rotina.ativaEm(LocalDate.of(2026, 11, 2).atTime(6, 59)));
        assertFalse(rotina.ativaEm(LocalDate.of(2026, 11, 2).atTime(7, 0)));
    }

    @Test public void reads24End() {
        Agenda agenda = parse(comBloco("23:00-24:00 estudo\n"));

        semErros(agenda);
        assertEquals(Minutos.DIA, agenda.normal().get(0).fimMin);
    }

    @Test public void rejectsZeroDuration() {
        erroNaLinha(parse(comBloco("08:00-08:00 estudo\n")), 6, "zero duration");
        erroNaLinha(parse(comBloco("24:00-24:00 estudo\n")), 6, "outside 00:00-24:00");
    }

    @Test public void rejectsBadTime() {
        erroNaLinha(parse(comBloco("25:00-26:00 estudo\n")), 6, "outside 00:00-24:00");
        erroNaLinha(parse(comBloco("08:60-09:00 estudo\n")), 6, "outside 00:00-24:00");
    }

    @Test public void rejectsUnknownBlock() {
        Agenda agenda = parse("rotina normal\n  seg-sex 08:00-12:00 naoexiste\n");

        erroNaLinha(agenda, 2, "unknown block 'naoexiste'");
        assertTrue(agenda.normal().isEmpty());
    }

    @Test public void rejectsEmptyBlock() {
        Agenda agenda = parse("bloco estudo\n  dnd: nao mexer\n  esconde:\n");

        erroNaLinha(agenda, 1, "does nothing");
        assertNull(agenda.perfil("estudo"));
    }

    @Test public void rejectsDuplicateBlock() {
        Agenda agenda = parse("bloco estudo\n  dnd: alarmes\n"
                + "bloco estudo\n  dnd: nada\n");

        erroNaLinha(agenda, 3, "duplicate block 'estudo'");
        assertEquals(NivelDnd.ALARMES, agenda.perfil("estudo").dnd);
    }

    @Test public void rejectsDuplicateRoutine() {
        Agenda agenda = parse("bloco estudo\n  dnd: nada\n"
                + "rotina normal\n  08:00-09:00 estudo\n"
                + "rotina normal\n  10:00-11:00 estudo\n");

        erroNaLinha(agenda, 5, "duplicate routine 'normal'");
        assertEquals(1, agenda.normal().size());
        assertEquals(8 * 60, agenda.normal().get(0).inicioMin);
    }

    @Test public void rejectsEntryOutsideRoutine() {
        Agenda agenda = parse("rotina normal\nbloco estudo\n  dnd: nada\n"
                + "  08:00-09:00 estudo\n");

        erroNaLinha(agenda, 4, "outside a routine");
    }

    @Test public void rejectsSettingOutsideBlock() {
        Agenda agenda = parse("rotina normal\n  dnd: nada\n");

        erroNaLinha(agenda, 2, "setting outside a block");
    }

    @Test public void rejectsBadDays() {
        erroNaLinha(parse(comBloco("sex-seg 08:00-12:00 estudo\n")), 6, "invalid days 'sex-seg'");
        erroNaLinha(parse(comBloco("xyz 08:00-12:00 estudo\n")), 6, "invalid days 'xyz'");
    }

    @Test public void routineCanBeEmpty() {
        Agenda agenda = parse("rotina normal\nbloco estudo\n  dnd: nada\n");

        semErros(agenda);
        assertTrue(agenda.normal().isEmpty());
    }

    @Test public void blockAfterRoutineIsValid() {
        Agenda agenda = parse("rotina normal\n  seg 08:00-12:00 estudo\n"
                + "bloco estudo\n  dnd: alarmes\n");

        semErros(agenda);
        assertEquals(1, agenda.normal().size());
        assertNotNull(agenda.perfil("estudo"));
    }

    @Test public void oldFormatBecomesLineError() {
        Agenda agenda = parse("12:30-18:00 estudo\nbloco estudo\n  dnd: nada\n");

        erroNaLinha(agenda, 1, "outside a routine; add 'rotina normal' above");
        assertTrue(agenda.normal().isEmpty());
    }

    @Test public void errorsAreSortedByLine() {
        Agenda agenda = parse("rotina normal\n  08:00-09:00 fantasma\n  25:00-26:00 estudo\n"
                + "bloco estudo\n  dnd: nada\n");

        assertEquals(2, agenda.erros().size());
        assertTrue(agenda.erros().get(0).startsWith("line 2:"));
        assertTrue(agenda.erros().get(1).startsWith("line 3:"));
    }

    @Test public void blockNameComparisonIsExactAfterTrim() {
        Agenda agenda = parse("bloco Estudo\n  dnd: nada\n"
                + "rotina normal\n  08:00-09:00 Estudo\n  09:00-10:00 estudo\n");

        assertEquals(1, agenda.normal().size());
        assertEquals("Estudo", agenda.normal().get(0).perfil);
        assertTrue(agenda.erros().get(0).contains("unknown block 'estudo'"));
    }

    @Test public void commentsAndBlankLinesAreIgnored() {
        Agenda agenda = parse("# topo\n\nbloco estudo\n  # apps\n  dnd: nada\n\nrotina normal\n\n"
                + "  seg 08:00-09:00 estudo\n# fim\n");

        semErros(agenda);
        assertEquals(1, agenda.normal().size());
    }
}
