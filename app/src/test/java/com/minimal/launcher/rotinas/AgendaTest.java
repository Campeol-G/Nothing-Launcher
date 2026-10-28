package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** The parsed text as a whole: blocks, routines and the lines that failed. */
public class AgendaTest {

    private static Perfil perfil(String nome) {
        return new Perfil(nome, NivelDnd.NAO_MEXER,
                Collections.emptyList(), Collections.emptyList());
    }

    private static Rotina entrada(String perfil) {
        return new Rotina(Dias.TODOS, 8 * 60, 12 * 60, perfil);
    }

    private static Map<String, Perfil> perfis(Perfil... itens) {
        Map<String, Perfil> mapa = new LinkedHashMap<>();
        for (Perfil perfil : itens) {
            mapa.put(perfil.nome, perfil);
        }
        return mapa;
    }

    @Test public void blocosUsadosIncluiNormalEPausa() {
        Agenda agenda = new Agenda(
                perfis(perfil("estudo"), perfil("ferias"), perfil("livre")),
                Collections.singletonList(entrada("estudo")),
                Collections.singletonList(entrada("ferias")),
                Collections.emptyList());

        assertEquals(new LinkedHashSet<>(Arrays.asList("estudo", "ferias")),
                agenda.blocosUsados());
    }

    @Test public void perfisMantemAOrdemDeDeclaracao() {
        Agenda agenda = new Agenda(
                perfis(perfil("estudo"), perfil("trabalho"), perfil("sono")),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        List<Perfil> perfis = new java.util.ArrayList<>(agenda.perfis());
        assertEquals("estudo", perfis.get(0).nome);
        assertEquals("trabalho", perfis.get(1).nome);
        assertEquals("sono", perfis.get(2).nome);
    }

    @Test public void entradaComBlocoInexistenteNaoEntra() {
        Agenda agenda = new Agenda(
                perfis(perfil("estudo")),
                Arrays.asList(entrada("estudo"), entrada("fantasma")),
                Collections.emptyList(), Collections.emptyList());

        assertEquals(Collections.singleton("estudo"), agenda.blocosUsados());
        assertFalse(agenda.vazia());
    }

    @Test public void agendaVaziaNaoTemBlocos() {
        Agenda agenda = new Agenda(perfis(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        assertTrue(agenda.vazia());
    }
}
