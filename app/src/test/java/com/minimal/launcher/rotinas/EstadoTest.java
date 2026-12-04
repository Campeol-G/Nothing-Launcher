package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** The answer for one instant: what the active entries add up to. */
public class EstadoTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 26);

    private static final Perfil ESTUDO = new Perfil("estudo", NivelDnd.NADA,
            Collections.singletonList("telefone"), Collections.singletonList("instagram"));
    private static final Perfil TRABALHO = new Perfil("trabalho", NivelDnd.ALARMES,
            Collections.singletonList("notas"), Collections.singletonList("tiktok"));

    private static Map<String, Perfil> perfis() {
        Map<String, Perfil> mapa = new LinkedHashMap<>();
        mapa.put(ESTUDO.nome, ESTUDO);
        mapa.put(TRABALHO.nome, TRABALHO);
        return mapa;
    }

    private static Ativa ativa(String perfil, int inicio, int fim) {
        return new Ativa(new Rotina(Dias.TODOS, inicio, fim, perfil), MONDAY);
    }

    private static List<Ativa> sobrepostas() {
        return Arrays.asList(ativa("estudo", 8 * 60, 12 * 60),
                ativa("trabalho", 11 * 60, 13 * 60));
    }

    @Test public void dndMaisRestritivoVence() {
        Estado estado = Estado.de(sobrepostas(), perfis(), false, null);

        assertEquals(NivelDnd.NADA, estado.dnd);
        assertTrue(estado.temAllowList);
    }

    @Test public void allowListsSeUnemEEscondidosSeUnem() {
        Estado estado = Estado.de(sobrepostas(), perfis(), false, null);

        assertEquals(new LinkedHashSet<>(Arrays.asList("telefone", "notas")),
                estado.nomesLiberados);
        assertEquals(new LinkedHashSet<>(Arrays.asList("instagram", "tiktok")),
                estado.nomesEscondidos);
    }

    @Test public void principalEhAEntradaQueComecouPrimeiro() {
        Estado estado = Estado.de(sobrepostas(), perfis(), false, null);

        assertEquals("estudo", estado.perfilPrincipal);
    }

    @Test public void chaveEhEstavelIndependenteDaOrdem() {
        List<Ativa> direta = sobrepostas();
        List<Ativa> inversa = new ArrayList<>(direta);
        Collections.reverse(inversa);

        Estado a = Estado.de(direta, perfis(), false, null);
        Estado b = Estado.de(inversa, perfis(), false, null);

        assertEquals(a.chave, b.chave);
        assertTrue(a.chave.contains("2026-10-26"));
        assertEquals(2, a.ativas.size());
    }

    @Test public void puladoNaoApagaAsEntradas() {
        Estado estado = Estado.de(sobrepostas(), perfis(), true, null);

        assertTrue(estado.pulado);
        assertEquals(2, estado.ativas.size());
        assertFalse(estado.ativo());
        assertEquals("estudo", estado.perfilPrincipal);
    }

    @Test public void estadoVazioNaoTemRestricao() {
        Estado estado = Estado.vazio();

        assertFalse(estado.ativo());
        assertTrue(estado.ativas.isEmpty());
        assertEquals(NivelDnd.NAO_MEXER, estado.dnd);
        assertFalse(estado.temAllowList);
        assertTrue(estado.nomesLiberados.isEmpty());
        assertTrue(estado.nomesEscondidos.isEmpty());
        assertNull(estado.proxima);
        assertNull(estado.perfilPrincipal);
        assertEquals("", estado.chave);
    }
}
