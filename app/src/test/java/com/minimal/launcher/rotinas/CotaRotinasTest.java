package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Two routine edits a week, six a month, one hit per creation day. */
public class CotaRotinasTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 10, 26);

    private static CotaRotinas.Registro registro(LocalDate data) {
        return new CotaRotinas.Registro(data, 0L);
    }

    private static List<CotaRotinas.Registro> registros(CotaRotinas.Registro... itens) {
        return Arrays.asList(itens);
    }

    @Test public void primeiraEdicaoNoDiaConta() {
        List<CotaRotinas.Registro> depois = CotaRotinas.registrar(
                Collections.emptyList(), SEGUNDA, 1L);

        assertEquals(1, depois.size());
        assertEquals(1, CotaRotinas.usadosNaSemana(depois, SEGUNDA));
        assertEquals(1, CotaRotinas.usadosNoMes(depois, SEGUNDA));
    }

    @Test public void segundaEdicaoNoMesmoDiaNaoConta() {
        List<CotaRotinas.Registro> antes = registros(registro(SEGUNDA));
        List<CotaRotinas.Registro> depois = CotaRotinas.registrar(
                antes, SEGUNDA, 2L);

        assertEquals(1, depois.size());
        assertEquals(1, CotaRotinas.usadosNaSemana(depois, SEGUNDA));
    }

    @Test public void diasDiferentesContamCada() {
        List<CotaRotinas.Registro> antes = registros(registro(SEGUNDA));
        List<CotaRotinas.Registro> depois = CotaRotinas.registrar(
                antes, SEGUNDA.plusDays(1), 2L);

        assertEquals(2, CotaRotinas.usadosNaSemana(depois, SEGUNDA.plusDays(1)));
        assertEquals(2, CotaRotinas.usadosNoMes(depois, SEGUNDA.plusDays(1)));
    }

    @Test public void permanenteMaisAjusteNoMesmoDiaContaUmaVez() {
        // One pool, keyed on creation day: a permanent save plus an ajuste
        // created the same day consume a single hit.
        List<CotaRotinas.Registro> antes = registros(registro(SEGUNDA));

        assertTrue(CotaRotinas.podeEditar(antes, SEGUNDA));
        List<CotaRotinas.Registro> depois = CotaRotinas.registrar(
                antes, SEGUNDA, 2L);

        assertEquals(1, depois.size());
    }

    @Test public void semanaViraNaSegunda() {
        LocalDate domingo = SEGUNDA.plusDays(6);
        List<CotaRotinas.Registro> antes = registros(registro(domingo));

        assertEquals(1, CotaRotinas.usadosNaSemana(antes, domingo));
        assertEquals(0, CotaRotinas.usadosNaSemana(antes, SEGUNDA.plusWeeks(1)));
        assertEquals(SEGUNDA.plusWeeks(1), CotaRotinas.proximoResetSemana(domingo));
    }

    @Test public void mesViraNoDiaUm() {
        LocalDate ultimo = LocalDate.of(2026, 10, 31);
        List<CotaRotinas.Registro> antes = registros(registro(ultimo));

        assertEquals(1, CotaRotinas.usadosNoMes(antes, ultimo));
        assertEquals(0, CotaRotinas.usadosNoMes(antes, LocalDate.of(2026, 11, 1)));
        assertEquals(LocalDate.of(2026, 11, 1), CotaRotinas.proximoResetMes(ultimo));
    }

    @Test public void limiteSemanalBloqueia() {
        List<CotaRotinas.Registro> cheia = registros(
                registro(SEGUNDA), registro(SEGUNDA.plusDays(1)));

        assertFalse(CotaRotinas.podeEditar(cheia, SEGUNDA.plusDays(2)));
        assertTrue(CotaRotinas.podeEditar(cheia, SEGUNDA));
    }

    @Test public void limiteMensalBloqueia() {
        List<CotaRotinas.Registro> cheia = registros(
                registro(LocalDate.of(2026, 10, 1)),
                registro(LocalDate.of(2026, 10, 2)),
                registro(LocalDate.of(2026, 10, 3)),
                registro(LocalDate.of(2026, 10, 4)),
                registro(LocalDate.of(2026, 10, 5)),
                registro(LocalDate.of(2026, 10, 6)));

        LocalDate dia15 = LocalDate.of(2026, 10, 15);
        assertFalse(CotaRotinas.podeEditar(cheia, dia15));
        assertEquals(0, CotaRotinas.usadosNaSemana(cheia, dia15));
        assertEquals(6, CotaRotinas.usadosNoMes(cheia, dia15));
    }

    @Test public void registrosAntigosNaoContam() {
        List<CotaRotinas.Registro> antigos = registros(
                registro(SEGUNDA.minusWeeks(2)),
                registro(LocalDate.of(2026, 9, 1)));

        assertEquals(0, CotaRotinas.usadosNaSemana(antigos, SEGUNDA));
        assertEquals(1, CotaRotinas.usadosNoMes(antigos, SEGUNDA));
    }

    @Test public void serializaEVolta() {
        List<CotaRotinas.Registro> antes = registros(
                new CotaRotinas.Registro(SEGUNDA, 123L),
                new CotaRotinas.Registro(SEGUNDA.plusDays(1), 456L));

        String texto = CotaRotinas.serializar(antes);
        List<CotaRotinas.Registro> depois = CotaRotinas.parse(texto);

        assertEquals(2, depois.size());
        assertEquals(SEGUNDA, depois.get(0).data);
        assertEquals(123L, depois.get(0).millis);
        assertTrue(texto.endsWith("\n"));
    }

    @Test public void linhaMalformadaEhIgnorada() {
        List<CotaRotinas.Registro> depois = CotaRotinas.parse(
                "2026-10-26|1\n"
                        + "sem data\n"
                        + "data ruim|2\n"
                        + "2026-10-26|nao numero\n"
                        + "2026-10-27|3\n");

        assertEquals(2, depois.size());
        assertEquals(SEGUNDA, depois.get(0).data);
    }

    @Test public void textoVazioNaoTemRegistros() {
        assertTrue(CotaRotinas.parse(null).isEmpty());
        assertTrue(CotaRotinas.parse("").isEmpty());
        assertEquals("", CotaRotinas.serializar(Collections.emptyList()));
    }

    @Test public void atalhosDeHistorico() {
        String historico = CotaRotinas.registrar("", SEGUNDA, 1L);

        assertTrue(CotaRotinas.podeEditar(historico, SEGUNDA));
        assertFalse(CotaRotinas.podeEditar(
                CotaRotinas.registrar(historico, SEGUNDA.plusDays(1), 2L),
                SEGUNDA.plusDays(2)));
    }
}
