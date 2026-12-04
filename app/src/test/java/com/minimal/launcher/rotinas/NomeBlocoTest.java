package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.Test;

/**
 * The name of a new block is checked before the text is written. The writer
 * trusts its caller, so a name with a line break would become a line of its own
 * in the text — and a name already in the text would rewrite that block.
 */
public class NomeBlocoTest {

    private static Set<String> existentes(String... nomes) {
        return new LinkedHashSet<>(Arrays.asList(nomes));
    }

    @Test public void acceptsAName() {
        assertNull(NomeBloco.problema("estudo", existentes("sono")));
    }

    @Test public void refusesEmptyName() {
        assertEquals(NomeBloco.Erro.VAZIO, NomeBloco.problema("", existentes()));
    }

    @Test public void refusesBlankName() {
        assertEquals(NomeBloco.Erro.VAZIO, NomeBloco.problema("   ", existentes()));
    }

    @Test public void refusesLineBreak() {
        assertEquals(NomeBloco.Erro.QUEBRA, NomeBloco.problema("estu\ndo", existentes()));
    }

    @Test public void refusesCarriageReturn() {
        assertEquals(NomeBloco.Erro.QUEBRA, NomeBloco.problema("estudo\r", existentes()));
    }

    @Test public void refusesANameTheTextAlreadyHas() {
        assertEquals(NomeBloco.Erro.EXISTE,
                NomeBloco.problema("estudo", existentes("estudo", "sono")));
    }

    @Test public void theNameIsComparedWithoutTheSpacesAround() {
        assertEquals(NomeBloco.Erro.EXISTE,
                NomeBloco.problema("  estudo  ", existentes("estudo")));
    }
}
