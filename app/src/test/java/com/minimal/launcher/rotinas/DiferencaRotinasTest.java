package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Normal vs pause: same hours and same effective rules count as equal. */
public class DiferencaRotinasTest {

    private static Perfil perfil(String nome, NivelDnd dnd, String... esconde) {
        return new Perfil(nome, dnd, Collections.emptyList(), Arrays.asList(esconde));
    }

    private static Map<String, Perfil> perfis(Perfil... itens) {
        Map<String, Perfil> mapa = new LinkedHashMap<>();
        for (Perfil perfil : itens) {
            mapa.put(perfil.nome, perfil);
        }
        return mapa;
    }

    private static Rotina entrada(DayOfWeek dia, int inicio, int fim, String perfil) {
        return new Rotina(EnumSet.of(dia), inicio, fim, perfil);
    }

    @Test public void ordemNaoImporta() {
        List<Rotina> normal = Arrays.asList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"),
                entrada(DayOfWeek.TUESDAY, 8 * 60, 12 * 60, "estudo"));
        List<Rotina> pausa = Arrays.asList(
                entrada(DayOfWeek.TUESDAY, 8 * 60, 12 * 60, "estudo"),
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"));
        Map<String, Perfil> perfis = perfis(perfil("estudo", NivelDnd.ALARMES, "tiktok"));

        assertTrue(DiferencaRotinas.iguais(normal, pausa, perfis));
    }

    @Test public void horarioDiferenteEhDiferente() {
        List<Rotina> normal = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"));
        List<Rotina> pausa = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 9 * 60, 12 * 60, "estudo"));
        Map<String, Perfil> perfis = perfis(perfil("estudo", NivelDnd.ALARMES));

        assertFalse(DiferencaRotinas.iguais(normal, pausa, perfis));
    }

    @Test public void nomeDiferenteComMesmasRegrasEhIgual() {
        List<Rotina> normal = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"));
        List<Rotina> pausa = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "ferias"));
        Map<String, Perfil> perfis = perfis(
                perfil("estudo", NivelDnd.ALARMES, "tiktok"),
                perfil("ferias", NivelDnd.ALARMES, "tiktok"));

        assertTrue(DiferencaRotinas.iguais(normal, pausa, perfis));
    }

    @Test public void regraDiferenteEhDiferente() {
        List<Rotina> normal = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"));
        List<Rotina> pausa = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "ferias"));
        Map<String, Perfil> perfis = perfis(
                perfil("estudo", NivelDnd.ALARMES, "tiktok"),
                perfil("ferias", NivelDnd.ALARMES));

        assertFalse(DiferencaRotinas.iguais(normal, pausa, perfis));
        assertTrue(DiferencaRotinas.iguais(normal, normal, perfis));
    }

    @Test public void ambasVaziasSaoIguais() {
        assertTrue(DiferencaRotinas.iguais(
                Collections.emptyList(), Collections.emptyList(),
                Collections.emptyMap()));
    }

    @Test public void pausaVaziaComNormalCheiaEhDiferente() {
        List<Rotina> normal = Collections.singletonList(
                entrada(DayOfWeek.MONDAY, 8 * 60, 12 * 60, "estudo"));

        assertFalse(DiferencaRotinas.iguais(normal, Collections.emptyList(),
                perfis(perfil("estudo", NivelDnd.ALARMES))));
    }
}
