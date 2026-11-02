package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * The tap screen writes back into the text. What matters is that it touches only
 * the block being edited: a tap that reformats the whole file would make the
 * text stop being the person's text.
 */
public class RotinaWriterTest {

    private static int contar(String texto, String trecho) {
        int total = 0;
        int indice = 0;
        while ((indice = texto.indexOf(trecho, indice)) >= 0) {
            total++;
            indice += trecho.length();
        }
        return total;
    }

    @Test public void replacesConfigAndKeepsComments() {
        String texto =
                "# minhas rotinas\n"
                        + "bloco estudo\n"
                        + "  dnd: alarmes\n"
                        + "  esconde: instagram\n"
                        + "\n"
                        + "rotina normal\n"
                        + "  seg-sex 08:00-12:00 estudo\n"
                        + "  seg-sex 14:00-18:00 estudo\n"
                        + "bloco trabalho\n"
                        + "  dnd: prioridade\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NADA,
                Arrays.asList("telefone", "notas"), Collections.singletonList("tiktok"));

        assertTrue(novo.contains("# minhas rotinas"));
        assertTrue(novo.contains("  dnd: nada\n"));
        assertTrue(novo.contains("  libera: telefone, notas\n"));
        assertTrue(novo.contains("  esconde: tiktok\n"));
        assertFalse(novo.contains("  esconde: instagram\n"));
        assertTrue(novo.contains("rotina normal\n  seg-sex 08:00-12:00 estudo\n"
                + "  seg-sex 14:00-18:00 estudo\n"));
        assertEquals(1, contar(novo, "bloco estudo"));
    }

    @Test public void insertsConfigWhenBlockHasNone() {
        String texto = "bloco corrida\nbloco estudo\n  dnd: alarmes\n";

        String novo = RotinaWriter.definirBloco(texto, "corrida", NivelDnd.NAO_MEXER,
                Collections.singletonList("spotify"), Collections.emptyList());

        assertEquals("bloco corrida\n  libera: spotify\nbloco estudo\n  dnd: alarmes\n", novo);
    }

    @Test public void removesLinesWhenListsBecomeEmpty() {
        String texto = "bloco estudo\n  dnd: alarmes\n  libera: telefone\n  esconde: instagram\n"
                + "rotina normal\n  seg 08:00-09:00 estudo\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NAO_MEXER,
                Collections.emptyList(), Collections.emptyList());

        assertEquals("bloco estudo\nrotina normal\n  seg 08:00-09:00 estudo\n", novo);
    }

    @Test public void doesNotTouchOtherBlocksOrRoutines() {
        String texto = "bloco estudo\n  dnd: alarmes\nbloco sono\n  dnd: nada\n"
                + "rotina normal\n  seg 23:00-07:00 sono\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.ALARMES,
                Collections.emptyList(), Collections.singletonList("instagram"));

        assertTrue(novo.contains("bloco sono\n  dnd: nada\n"));
        assertTrue(novo.contains("rotina normal\n  seg 23:00-07:00 sono\n"));
        assertTrue(novo.contains("bloco estudo\n  dnd: alarmes\n  esconde: instagram\n"));
    }

    @Test public void blockUsedByManyEntriesHasOneDefinition() {
        String texto = "bloco estudo\n  dnd: alarmes\n"
                + "rotina normal\n  seg 08:00-12:00 estudo\n  ter 08:00-12:00 estudo\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.ALARMES,
                Collections.emptyList(), Collections.singletonList("instagram"));

        assertEquals(1, contar(novo, "bloco estudo"));
        assertTrue(novo.contains("  seg 08:00-12:00 estudo\n  ter 08:00-12:00 estudo\n"));
    }

    @Test public void similarNamesAreNotTouched() {
        String texto = "bloco estudo2\n  dnd: alarmes\nbloco estudo\n  dnd: nada\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NADA,
                Collections.singletonList("notas"), Collections.emptyList());

        assertTrue(novo.contains("bloco estudo2\n  dnd: alarmes\n"));
        assertTrue(novo.contains("bloco estudo\n  dnd: nada\n  libera: notas\n"));
    }

    @Test public void keepsTrailingNewline() {
        String texto = "bloco estudo\n  dnd: alarmes\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NADA,
                Collections.emptyList(), Collections.emptyList());

        assertTrue(novo.endsWith("\n"));
    }

    @Test public void unknownBlockIsInsertedAtEnd() {
        String texto = "bloco estudo\n  dnd: alarmes\nrotina normal\n  seg 08:00-12:00 estudo\n";

        String novo = RotinaWriter.definirBloco(texto, "academia", NivelDnd.NADA,
                Collections.singletonList("spotify"), Collections.emptyList());

        assertTrue(novo.contains("bloco estudo\n  dnd: alarmes\n"));
        assertTrue(novo.contains("bloco academia\n"));
        assertTrue(novo.contains("  dnd: nada\n"));
        assertTrue(novo.contains("  libera: spotify\n"));
        assertTrue(novo.contains("rotina normal\n  seg 08:00-12:00 estudo\n"));
        assertTrue(novo.endsWith("\n"));

        Agenda agenda = RotinaParser.parse(novo);
        assertTrue(agenda.erros().toString(), agenda.erros().isEmpty());
        assertEquals(NivelDnd.NADA, agenda.perfil("academia").dnd);
        assertEquals(Collections.singletonList("spotify"), agenda.perfil("academia").libera);
        assertEquals(NivelDnd.ALARMES, agenda.perfil("estudo").dnd);
    }

    @Test public void emptyNameReturnsUnchanged() {
        String texto = "bloco estudo\n  dnd: alarmes\n";

        assertEquals(texto, RotinaWriter.definirBloco(texto, "   ", NivelDnd.NADA,
                Collections.singletonList("spotify"), Collections.emptyList()));
    }

    @Test public void insertedBlockEndsTheTextWithNewline() {
        String texto = "bloco estudo\n  dnd: alarmes";

        String novo = RotinaWriter.definirBloco(texto, "academia", NivelDnd.NADA,
                Collections.singletonList("spotify"), Collections.emptyList());

        assertTrue(novo.endsWith("\n"));
        assertTrue(novo.contains("  dnd: alarmes\nbloco academia\n"));
    }

    @Test public void writesDndOnlyWhenNotNaoMexer() {
        String texto = "bloco estudo\n  dnd: alarmes\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NAO_MEXER,
                Collections.singletonList("notas"), Collections.emptyList());

        assertFalse(novo.contains("dnd:"));
        assertTrue(novo.contains("  libera: notas\n"));
    }

    @Test public void joinsListsWithCommaSpace() {
        String texto = "bloco estudo\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.ALARMES,
                Arrays.asList(" telefone ", "notas", "telefone", ""),
                Arrays.asList("instagram", "tiktok"));

        assertTrue(novo.contains("  libera: telefone, notas\n"));
        assertTrue(novo.contains("  esconde: instagram, tiktok\n"));
    }

    @Test public void keepsUnresolvedNames() {
        List<String> nomes = Arrays.asList("app que não existe", "outro");
        String novo = RotinaWriter.definirBloco("bloco estudo\n", "estudo",
                NivelDnd.NAO_MEXER, nomes, Collections.emptyList());

        assertTrue(novo.contains("  libera: app que não existe, outro\n"));
    }

    @Test public void outputIsStillParsed() {
        String texto = "bloco estudo\n  dnd: alarmes\n"
                + "rotina normal\n  seg-sex 08:00-12:00 estudo\n";

        String novo = RotinaWriter.definirBloco(texto, "estudo", NivelDnd.NADA,
                Collections.singletonList("telefone"), Collections.singletonList("instagram"));

        Agenda agenda = RotinaParser.parse(novo);
        assertTrue(agenda.erros().toString(), agenda.erros().isEmpty());
        assertEquals(NivelDnd.NADA, agenda.perfil("estudo").dnd);
        assertEquals(Collections.singletonList("telefone"), agenda.perfil("estudo").libera);
        assertEquals(Collections.singletonList("instagram"), agenda.perfil("estudo").esconde);
    }
}
