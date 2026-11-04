package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public final class CotaUnicaTest {

    private static final LocalDate SEG = LocalDate.of(2026, 11, 2);

    private static List<CotaUnica.Registro> dias(LocalDate... datas) {
        List<CotaUnica.Registro> registros = new ArrayList<>();
        for (LocalDate data : datas) {
            registros = CotaUnica.registrar(registros, data, 1L);
        }
        return registros;
    }

    @Test public void poolCompartilhadoValeParaQualquerCaminho() {
        // 4 dias distintos na mesma semana esgotam; o 5o dia é recusado mesmo
        // com extras intactos (o teto semanal passa antes das extras).
        List<CotaUnica.Registro> registros = dias(SEG, SEG.plusDays(1),
                SEG.plusDays(2), SEG.plusDays(3));
        CotaUnica.Extras extras = CotaUnica.Extras.vazios();
        assertFalse(CotaUnica.podeEditar(registros, SEG.plusDays(4), extras));
    }

    @Test public void extrasSoAposMensalEsgotada() {
        // 12 dias distintos em dezembro (3 por semana) esgotam a mensal; no dia
        // 29 a semana atual está livre, então a saída é a extra.
        List<CotaUnica.Registro> registros = dias(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 8),
                LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 22),
                LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 24));
        LocalDate hoje = LocalDate.of(2026, 12, 29);
        CotaUnica.Extras extras = CotaUnica.Extras.vazios();
        assertFalse(CotaUnica.podeEditarSemExtras(registros, hoje));
        assertTrue(CotaUnica.podeEditar(registros, hoje, extras));
        extras = CotaUnica.usarExtra(extras, hoje);
        assertEquals(1, extras.usosNaJanela(hoje));
    }

    @Test public void extrasLimitadasATresNaJanelaDe60Dias() {
        CotaUnica.Extras extras = CotaUnica.Extras.vazios();
        LocalDate hoje = LocalDate.of(2026, 11, 4);
        extras = CotaUnica.usarExtra(extras, hoje);
        extras = CotaUnica.usarExtra(extras, hoje.plusDays(1));
        extras = CotaUnica.usarExtra(extras, hoje.plusDays(2));
        assertEquals(3, extras.usosNaJanela(hoje.plusDays(2)));
        // 4a extra dentro da janela é recusada.
        List<CotaUnica.Registro> registros = dias(LocalDate.of(2026, 1, 5));
        assertFalse(CotaUnica.podeEditarComExtras(registros, hoje.plusDays(3), extras));
        // Aos 61 dias a janela rolou: novos usos abrem outra janela.
        assertEquals(0, extras.usosNaJanela(hoje.plusDays(61)));
    }

    @Test public void extrasDescartadasNaRecargaMensal() {
        CotaUnica.Extras extras = CotaUnica.usarExtra(
                CotaUnica.Extras.vazios(), LocalDate.of(2026, 11, 20));
        // Mês novo com cota mensal livre descarta as extras (sem acumular).
        List<CotaUnica.Registro> registros = new ArrayList<>();
        LocalDate dezembro = LocalDate.of(2026, 12, 5);
        List<CotaUnica.Registro> novos = CotaUnica.registrarComExtras(
                registros, dezembro, 1L, extras).registros;
        CotaUnica.Extras limpas = CotaUnica.registrarComExtras(
                registros, dezembro, 1L, extras).extras;
        assertEquals(1, novos.size());
        assertEquals(0, limpas.usosNaJanela(dezembro));
    }

    @Test public void segundoGastoDoDiaSaiDeGraca() {
        List<CotaUnica.Registro> registros = dias(SEG);
        assertTrue(CotaUnica.podeEditarSemExtras(registros, SEG));
        assertEquals(1, CotaUnica.registrar(registros, SEG, 2L).size());
    }
}
