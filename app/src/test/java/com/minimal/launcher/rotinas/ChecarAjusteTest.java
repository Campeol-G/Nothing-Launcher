package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** The adjustment/swap decision: bounds plus the shared routine quota. */
public class ChecarAjusteTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 30);

    private static List<Ajustes.Entrada> entradas() {
        Ajustes.Entrada e = new Ajustes.Entrada(Dias.deTexto("seg"),
                Minutos.deTexto("08:00", false), Minutos.deTexto("12:00", true),
                "estudo", "ALARMES||");
        return Collections.singletonList(e);
    }

    private static List<CotaRotinas.Registro> cota(LocalDate... dias) {
        CotaRotinas.Registro[] registros = new CotaRotinas.Registro[dias.length];
        for (int i = 0; i < dias.length; i++) {
            registros[i] = new CotaRotinas.Registro(dias[i], 1L);
        }
        return Arrays.asList(registros);
    }

    @Test public void cotaEsgotadaRecusaAjuste() {
        Modo.ChecagemRotina decisao = Modo.checarAjuste(HOJE.plusDays(2), entradas(),
                true, Pausa.nenhuma(), Ajustes.vazio(),
                cota(HOJE.minusDays(1), HOJE.minusDays(2)), HOJE);

        assertEquals("Routine edit limit reached; the week resets on 2026-11-02",
                decisao.erro);
    }

    @Test public void cotaEsgotadaRecusaTroca() {
        Modo.ChecagemRotina decisao = Modo.checarTroca(HOJE.plusDays(2), HOJE.plusDays(4),
                true, Pausa.nenhuma(), Ajustes.vazio(),
                cota(HOJE.minusDays(1), HOJE.minusDays(2)), HOJE);

        assertTrue(decisao.erro.startsWith("Routine edit limit reached"));
    }

    @Test public void mesmaDataNaoConsomeDeNovo() {
        Modo.ChecagemRotina decisao = Modo.checarAjuste(HOJE.plusDays(2), entradas(),
                true, Pausa.nenhuma(), Ajustes.vazio(), cota(HOJE), HOJE);

        assertNull(decisao.erro);
    }

    @Test public void desligadasRecusamAjuste() {
        Modo.ChecagemRotina decisao = Modo.checarAjuste(HOJE.plusDays(2), entradas(),
                false, Pausa.nenhuma(), Ajustes.vazio(),
                Collections.emptyList(), HOJE);

        assertEquals("Turn routines on to adjust a day.", decisao.erro);
    }

    @Test public void desligadasRecusamTroca() {
        Modo.ChecagemRotina decisao = Modo.checarTroca(HOJE.plusDays(2), HOJE.plusDays(4),
                false, Pausa.nenhuma(), Ajustes.vazio(),
                Collections.emptyList(), HOJE);

        assertEquals("Turn routines on to swap days.", decisao.erro);
    }

    @Test public void ajusteValidoPassaComCotaLivre() {
        Modo.ChecagemRotina decisao = Modo.checarAjuste(HOJE.plusDays(2), entradas(),
                true, Pausa.nenhuma(), Ajustes.vazio(),
                Collections.emptyList(), HOJE);

        assertNull(decisao.erro);
    }

    @Test public void trocaDeDoisDiasVaziosEhRecusada() {
        Modo.ChecagemRotina decisao = Modo.checarTroca(HOJE.plusDays(2), HOJE.plusDays(4),
                true, Pausa.nenhuma(), Ajustes.vazio(),
                Collections.emptyList(), HOJE, false, false);

        assertEquals("Both days are empty — nothing to swap.", decisao.erro);
    }

    @Test public void trocaComUmDiaCheioPassa() {
        Modo.ChecagemRotina decisao = Modo.checarTroca(HOJE.plusDays(2), HOJE.plusDays(4),
                true, Pausa.nenhuma(), Ajustes.vazio(),
                Collections.emptyList(), HOJE, true, false);

        assertNull(decisao.erro);
    }
}
