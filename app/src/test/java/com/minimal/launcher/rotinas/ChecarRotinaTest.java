package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** What a routine-text or block save may do: the decision, before any write. */
public class ChecarRotinaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 30);

    private static Agenda agenda(String texto) {
        return RotinaParser.parse(texto);
    }

    private static String normal(String entradas) {
        return "bloco estudo\n  dnd: alarmes\n  libera: telefone\n"
                + "bloco livre\n  dnd: nao mexer\n"
                + "rotina normal\n" + entradas
                + "rotina pausa\n";
    }

    private static String comPausa(String normal, String pausa) {
        return "bloco estudo\n  dnd: alarmes\n  libera: telefone\n"
                + "bloco livre\n  dnd: nao mexer\n"
                + "rotina normal\n" + normal
                + "rotina pausa\n" + pausa;
    }

    private static List<CotaRotinas.Registro> cota(LocalDate... dias) {
        CotaRotinas.Registro[] registros = new CotaRotinas.Registro[dias.length];
        for (int i = 0; i < dias.length; i++) {
            registros[i] = new CotaRotinas.Registro(dias[i], 1L);
        }
        return Arrays.asList(registros);
    }

    private static Modo.ChecagemRotina checar(Agenda ativa, Agenda nova,
                                              boolean ligadas, Pausa pausa,
                                              List<CotaRotinas.Registro> registros) {
        return Modo.checarRotina(nova, ativa, ligadas, pausa, registros, HOJE);
    }

    @Test public void desligadasAceitamTudo() {
        // Setup mode: no quota, no phrase, no pause locks — even equal routines.
        String texto = comPausa("  seg 08:00-12:00 estudo\n", "  seg 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);

        Modo.ChecagemRotina decisao = checar(agenda(texto), agenda(texto), false, pausa,
                cota(HOJE.minusDays(1), HOJE.minusDays(2)));

        assertNull(decisao.erro);
        assertFalse(decisao.orcamento);
    }

    @Test public void desligadasAceitamRotinaIgualadaAPausa() {
        // Assembly mode: routines off, and the pause routine still says what
        // the normal one says — a block save must not be refused for that.
        String texto = comPausa("  seg 08:00-12:00 estudo\n", "  seg 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);

        Modo.ChecagemRotina decisao = Modo.checarBloco(agenda(texto), false, pausa,
                "estudo", Collections.emptyList(), HOJE);

        assertNull(decisao.erro);
    }

    @Test public void ligadasRecusamRotinaIgualadaAPausa() {
        // With routines on the pause routine still has to say something else.
        String texto = comPausa("  seg 08:00-12:00 estudo\n", "  seg 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);

        Modo.ChecagemRotina decisao = Modo.checarBloco(agenda(texto), true, pausa,
                "estudo", Collections.emptyList(), HOJE);

        assertEquals("Pause routine must differ from the normal one", decisao.erro);
    }

    @Test public void blocoUsadoEsgotadoTemMensagemPropria() {
        // A block a routine uses spends the block quota; when the week is
        // full the save is refused with the day the quota opens again.
        String texto = normal("  seg 08:00-12:00 estudo\n");
        List<CotaBlocos.Registro> registros = Arrays.asList(
                new CotaBlocos.Registro("estudo", HOJE.minusDays(1), 1L),
                new CotaBlocos.Registro("estudo", HOJE.minusDays(2), 1L),
                new CotaBlocos.Registro("livre", HOJE.minusDays(3), 1L));

        Modo.ChecagemRotina decisao = Modo.checarBloco(agenda(texto), true,
                Pausa.nenhuma(), "estudo", registros, HOJE);

        assertNotNull(decisao.erro);
        assertTrue(decisao.erro.startsWith("Block edit limit reached"));
        assertTrue(decisao.erro.contains("the week resets on 2026-11-02"));
    }

    @Test public void rotinaNormalLivrePassaSemOrcamento() {
        String ativa = normal("  seg 08:00-12:00 estudo\n");
        String nova = normal("  seg 09:00-12:00 estudo\n");

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true,
                Pausa.nenhuma(), Collections.emptyList());

        assertNull(decisao.erro);
        assertFalse(decisao.orcamento);
    }

    @Test public void pausaIgualadaEhRecusada() {
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "");
        String nova = comPausa("  seg 08:00-12:00 estudo\n",
                "  seg 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                Collections.emptyList());

        assertNotNull(decisao.erro);
    }

    @Test public void orcamentoEsgotadoTemMensagemPropria() {
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        String nova = comPausa("  seg 08:00-12:00 estudo\n", "  qua 08:00-12:00 estudo\n");
        // Active pause (covers HOJE), both budgets spent, quota free.
        Pausa pausa = Pausa.ler("2026-10-28", "2026-11-06", 1, 2);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                Collections.emptyList());

        assertEquals("Pause routine can be edited twice at most", decisao.erro);
    }

    @Test public void cotaEsgotadaTemMensagemPropria() {
        String ativa = normal("  seg 08:00-12:00 estudo\n");
        String nova = normal("  seg 09:00-12:00 estudo\n");

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, Pausa.nenhuma(),
                cota(HOJE.minusDays(1), HOJE.minusDays(2)));

        assertNotNull(decisao.erro);
        assertTrue(decisao.erro.startsWith("Routine edit limit reached"));
    }

    @Test public void cotaVenceOrcamentoQuandoOsDoisEsgotam() {
        // Both promises are spent: the quota speaks first, because its
        // message says the day the count opens again.
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        String nova = comPausa("  seg 08:00-12:00 estudo\n", "  qua 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-10-28", "2026-11-06", 1, 2);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                cota(HOJE.minusDays(1), HOJE.minusDays(2)));

        assertNotNull(decisao.erro);
        assertTrue(decisao.erro.startsWith("Routine edit limit reached"));
        assertTrue(decisao.erro.contains("the week resets on 2026-11-02"));
    }

    @Test public void edicaoAtivaConsomeOrcamentoECota() {
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        String nova = comPausa("  seg 08:00-12:00 estudo\n", "  qua 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-10-28", "2026-11-06", 1, 1);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                Collections.emptyList());

        assertNull(decisao.erro);
        assertTrue(decisao.orcamento);
        assertTrue(CotaRotinas.podeEditar(Collections.emptyList(), HOJE));
    }

    @Test public void pausaFuturaNaoConsomeOrcamento() {
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        String nova = comPausa("  seg 08:00-12:00 estudo\n", "  qua 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-11-02", "2026-11-06", 0, 0);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                Collections.emptyList());

        assertNull(decisao.erro);
        assertFalse(decisao.orcamento);
    }

    @Test public void segundoSaveNoDiaSaiDeGraca() {
        String ativa = normal("  seg 08:00-12:00 estudo\n");
        String nova = normal("  seg 09:00-12:00 estudo\n");

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, Pausa.nenhuma(),
                cota(HOJE));

        assertNull(decisao.erro);
    }

    @Test public void normalPodeMudarComPausaAtiva() {
        // With an active pause the normal routine stays editable: it applies
        // after the pause, so it touches neither budget nor quota beyond the
        // single daily hit.
        String ativa = comPausa("  seg 08:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        String nova = comPausa("  seg 09:00-12:00 estudo\n", "  ter 08:00-12:00 estudo\n");
        Pausa pausa = Pausa.ler("2026-10-28", "2026-11-06", 1, 2);

        Modo.ChecagemRotina decisao = checar(agenda(ativa), agenda(nova), true, pausa,
                Collections.emptyList());

        assertNull(decisao.erro);
        assertFalse(decisao.orcamento);
    }
}
