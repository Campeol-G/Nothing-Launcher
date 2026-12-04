package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Three blocks a week, nine a month, one edit per block per day. */
public class CotaBlocosTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 10, 26);

    private static CotaBlocos.Registro registro(String bloco, LocalDate data) {
        return new CotaBlocos.Registro(bloco, data, 0L);
    }

    private static List<CotaBlocos.Registro> registros(CotaBlocos.Registro... itens) {
        return Arrays.asList(itens);
    }

    @Test public void primeiraEdicaoDoBlocoNoDiaConta() {
        List<CotaBlocos.Registro> depois = CotaBlocos.registrar(
                Collections.emptyList(), "estudo", SEGUNDA, 1L);

        assertEquals(1, depois.size());
        assertEquals(1, CotaBlocos.usadosNaSemana(depois, SEGUNDA));
        assertEquals(1, CotaBlocos.usadosNoMes(depois, SEGUNDA));
    }

    @Test public void segundaEdicaoDoMesmoBlocoNoMesmoDiaNaoConta() {
        List<CotaBlocos.Registro> antes = registros(registro("estudo", SEGUNDA));
        List<CotaBlocos.Registro> depois = CotaBlocos.registrar(
                antes, "estudo", SEGUNDA, 2L);

        assertEquals(1, depois.size());
        assertEquals(1, CotaBlocos.usadosNaSemana(depois, SEGUNDA));
    }

    @Test public void blocosDiferentesNoMesmoDiaContamCada() {
        List<CotaBlocos.Registro> antes = registros(registro("estudo", SEGUNDA));
        List<CotaBlocos.Registro> depois = CotaBlocos.registrar(
                antes, "academia", SEGUNDA, 2L);

        assertEquals(2, CotaBlocos.usadosNaSemana(depois, SEGUNDA));
        assertEquals(2, CotaBlocos.usadosNoMes(depois, SEGUNDA));
    }

    @Test public void semanaViraNaSegunda() {
        LocalDate domingo = SEGUNDA.plusDays(6);
        List<CotaBlocos.Registro> antes = registros(registro("estudo", domingo));

        assertEquals(1, CotaBlocos.usadosNaSemana(antes, domingo));
        assertEquals(0, CotaBlocos.usadosNaSemana(antes, SEGUNDA.plusWeeks(1)));
        assertEquals(SEGUNDA.plusWeeks(1), CotaBlocos.proximoResetSemana(domingo));
    }

    @Test public void mesViraNoDiaUm() {
        LocalDate ultimo = LocalDate.of(2026, 10, 31);
        List<CotaBlocos.Registro> antes = registros(registro("estudo", ultimo));

        assertEquals(1, CotaBlocos.usadosNoMes(antes, ultimo));
        assertEquals(0, CotaBlocos.usadosNoMes(antes, LocalDate.of(2026, 11, 1)));
        assertEquals(LocalDate.of(2026, 11, 1), CotaBlocos.proximoResetMes(ultimo));
    }

    @Test public void limiteSemanalBloqueia() {
        List<CotaBlocos.Registro> cheia = registros(
                registro("a", SEGUNDA), registro("b", SEGUNDA), registro("c", SEGUNDA));

        assertFalse(CotaBlocos.podeEditar(cheia, "d", SEGUNDA));
        assertTrue(CotaBlocos.podeEditar(cheia, "a", SEGUNDA));
    }

    @Test public void limiteMensalBloqueia() {
        List<CotaBlocos.Registro> cheia = registros(
                registro("a", LocalDate.of(2026, 10, 1)),
                registro("b", LocalDate.of(2026, 10, 2)),
                registro("c", LocalDate.of(2026, 10, 3)),
                registro("d", LocalDate.of(2026, 10, 4)),
                registro("e", LocalDate.of(2026, 10, 5)),
                registro("f", LocalDate.of(2026, 10, 6)),
                registro("g", LocalDate.of(2026, 10, 7)),
                registro("h", LocalDate.of(2026, 10, 8)),
                registro("i", LocalDate.of(2026, 10, 9)));

        LocalDate dia15 = LocalDate.of(2026, 10, 15);
        assertFalse(CotaBlocos.podeEditar(cheia, "j", dia15));
        // The week (12-18) is empty, but the month is not: the limit is the older one.
        assertEquals(0, CotaBlocos.usadosNaSemana(cheia, dia15));
        assertEquals(9, CotaBlocos.usadosNoMes(cheia, dia15));
    }

    @Test public void registroDoMesmoBlocoHojePassaMesmoComCotaCheia() {
        List<CotaBlocos.Registro> cheia = registros(
                registro("a", SEGUNDA), registro("b", SEGUNDA), registro("c", SEGUNDA));

        assertTrue(CotaBlocos.podeEditar(cheia, "b", SEGUNDA));
    }

    @Test public void registrosAntigosNaoContam() {
        List<CotaBlocos.Registro> antigos = registros(
                registro("a", SEGUNDA.minusWeeks(2)),
                registro("b", LocalDate.of(2026, 9, 1)));

        assertEquals(0, CotaBlocos.usadosNaSemana(antigos, SEGUNDA));
        // The record from two weeks ago is still in October, so it counts there.
        assertEquals(1, CotaBlocos.usadosNoMes(antigos, SEGUNDA));
    }

    @Test public void duplicatasNoArquivoContamUmaVez() {
        List<CotaBlocos.Registro> duplicados = registros(
                registro("estudo", SEGUNDA), registro("estudo", SEGUNDA));

        assertEquals(1, CotaBlocos.usadosNaSemana(duplicados, SEGUNDA));
        assertEquals(1, CotaBlocos.usadosNoMes(duplicados, SEGUNDA));
    }

    @Test public void serializaEVolta() {
        List<CotaBlocos.Registro> antes = registros(
                new CotaBlocos.Registro("estudo", SEGUNDA, 123L),
                new CotaBlocos.Registro("academia", SEGUNDA.plusDays(1), 456L));

        String texto = CotaBlocos.serializar(antes);
        List<CotaBlocos.Registro> depois = CotaBlocos.parse(texto);

        assertEquals(2, depois.size());
        assertEquals("estudo", depois.get(0).bloco);
        assertEquals(SEGUNDA, depois.get(0).data);
        assertEquals(123L, depois.get(0).millis);
        assertTrue(texto.endsWith("\n"));
    }

    @Test public void nomeComPipeSobrevive() {
        List<CotaBlocos.Registro> antes = registros(
                new CotaBlocos.Registro("estudo|noite", SEGUNDA, 1L));

        List<CotaBlocos.Registro> depois = CotaBlocos.parse(CotaBlocos.serializar(antes));

        assertEquals(1, depois.size());
        assertEquals("estudo|noite", depois.get(0).bloco);
    }

    @Test public void linhaMalformadaEhIgnorada() {
        List<CotaBlocos.Registro> depois = CotaBlocos.parse(
                "estudo|2026-10-26|1\n"
                        + "sem data|1\n"
                        + "estudo|data ruim|2\n"
                        + "estudo|2026-10-26|nao numero\n"
                        + "academia|2026-10-27|3\n");

        assertEquals(2, depois.size());
        assertEquals("estudo", depois.get(0).bloco);
        assertEquals("academia", depois.get(1).bloco);
    }

    @Test public void textoVazioNaoTemRegistros() {
        assertTrue(CotaBlocos.parse(null).isEmpty());
        assertTrue(CotaBlocos.parse("").isEmpty());
        assertEquals("", CotaBlocos.serializar(Collections.emptyList()));
    }
}
