package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The Do Not Disturb decision: whether to apply the block's level, restore the
 * level that was there before, or accept that somebody changed it by hand. The
 * dangerous mistake is restoring over a person's choice or forgetting to
 * restore after a block; both are decided here, with no Android in the way.
 */
public class DndPlanoTest {

    @Test public void semAcessoNaoMexe() {
        DndPlano plano = DndPlano.decidir(4, 4, 4, 1, false, true);

        assertEquals(DndPlano.Acao.NADA, plano.acao);
    }

    @Test public void semRegistroAplicaEDevolve() {
        DndPlano plano = DndPlano.decidir(4, 1, 0, 0, true, true);

        assertEquals(DndPlano.Acao.APLICAR, plano.acao);
        assertEquals(4, plano.filtro);
        assertEquals(4, plano.aplicado);
        assertEquals(1, plano.anterior);
        assertFalse(plano.avisar);
        assertFalse(plano.limparSeSucesso);
    }

    @Test public void reafirmaQuandoMudamPorFora() {
        DndPlano plano = DndPlano.decidir(4, 2, 4, 1, true, true);

        assertEquals(DndPlano.Acao.APLICAR, plano.acao);
        assertEquals(4, plano.filtro);
        assertTrue(plano.avisar);
        assertEquals(1, plano.anterior);
    }

    @Test public void atualizaAplicadoQuandoNivelMuda() {
        DndPlano plano = DndPlano.decidir(4, 4, 2, 1, true, true);

        assertEquals(DndPlano.Acao.GRAVAR, plano.acao);
        assertEquals(4, plano.aplicado);
        assertEquals(1, plano.anterior);
    }

    @Test public void naoAtualizaAnteriorNaReafirmacao() {
        DndPlano primeiro = DndPlano.decidir(4, 2, 4, 1, true, true);
        DndPlano segundo = DndPlano.decidir(4, 3, 4, primeiro.anterior, true, true);

        assertEquals(1, primeiro.anterior);
        assertEquals(1, segundo.anterior);
        assertEquals(DndPlano.Acao.APLICAR, segundo.acao);
    }

    @Test public void restauraSomenteSeAindaEhNosso() {
        DndPlano plano = DndPlano.decidir(0, 4, 4, 1, true, true);

        assertEquals(DndPlano.Acao.RESTAURAR, plano.acao);
        assertEquals(1, plano.filtro);
        assertTrue(plano.limparSeSucesso);
        assertFalse(plano.avisar);
    }

    @Test public void mudancaManualVence() {
        DndPlano plano = DndPlano.decidir(0, 3, 4, 1, true, true);

        assertEquals(DndPlano.Acao.LIMPAR, plano.acao);
        assertTrue(plano.avisar);
    }

    @Test public void rebootNaoGeraAvisoFalso() {
        DndPlano plano = DndPlano.decidir(0, 3, 4, 1, true, false);

        assertEquals(DndPlano.Acao.LIMPAR, plano.acao);
        assertFalse(plano.avisar);
    }

    @Test public void leituraDesconhecidaRestauraAnterior() {
        DndPlano comAnterior = DndPlano.decidir(0, 0, 4, 1, true, true);
        DndPlano semAnterior = DndPlano.decidir(0, 0, 4, 0, true, true);

        assertEquals(DndPlano.Acao.RESTAURAR, comAnterior.acao);
        assertEquals(1, comAnterior.filtro);
        assertTrue(comAnterior.limparSeSucesso);

        assertEquals(DndPlano.Acao.RESTAURAR, semAnterior.acao);
        assertEquals(1, semAnterior.filtro);
        assertTrue(semAnterior.limparSeSucesso);
    }

    @Test public void nivelQueNaoMexeNaoAplica() {
        assertEquals(DndPlano.Acao.NADA, DndPlano.decidir(0, 4, 0, 0, true, true).acao);
        assertEquals(DndPlano.Acao.NADA, DndPlano.decidir(0, 4, 0, 0, true, false).acao);
    }

    @Test public void sistemaJaNoNivelSoGrava() {
        DndPlano plano = DndPlano.decidir(4, 4, 0, 0, true, true);

        assertEquals(DndPlano.Acao.GRAVAR, plano.acao);
        assertEquals(4, plano.aplicado);
        assertEquals(4, plano.anterior);
        assertFalse(plano.avisar);
    }

    @Test public void gravarPreservaOAnteriorOriginal() {
        DndPlano plano = DndPlano.decidir(4, 4, 2, 1, true, true);

        assertEquals(1, plano.anterior);
        assertEquals(4, plano.filtro);
    }

    @Test public void registroSemBlocoEhLimpo() {
        // The block is gone but the system is still at the level the record
        // applied: restore is a no-op, and the record is dropped after it.
        DndPlano plano = DndPlano.decidir(0, 4, 4, 4, true, true);

        assertEquals(DndPlano.Acao.RESTAURAR, plano.acao);
        assertEquals(4, plano.filtro);
        assertTrue(plano.limparSeSucesso);
        assertFalse(plano.avisar);
    }

    @Test public void reafirmacaoAposRebootNaoAvisa() {
        DndPlano plano = DndPlano.decidir(4, 2, 4, 1, true, false);

        assertEquals(DndPlano.Acao.APLICAR, plano.acao);
        assertFalse(plano.avisar);
    }
}
