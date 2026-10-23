package com.minimal.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Quando o arrasto horizontal assume o gesto.
 *
 * Fora da View para poder testar: sem isso não há como garantir que o gesto em
 * qualquer lugar da tela não roube a rolagem da lista.
 */
public class SideGesturePolicyTest {

    // Densidade do aparelho de teste: 1080px de largura a 2.156 dá ~500dp.
    private static final float DENSIDADE = 2.156f;
    private static final float LARGURA = 1080f;
    private static final float SLOP = 17f; // ~8dp

    @Test public void arrastoDeLadoNoMeioDaTelaAssume() {
        // Antes a faixa lateral recusava este arrasto; hoje é o caminho normal.
        assertTrue(SideGesturePolicy.assume(200f, 10f, SLOP));
    }

    @Test public void arrastoVerticalNaoAssume() {
        // Rolar a lista e o gesto de abrir a busca não são nossos.
        assertFalse(SideGesturePolicy.assume(10f, 200f, SLOP));
    }

    @Test public void arrastoDiagonalNaoAssume() {
        // Na diagonal não dá para saber de que lado a pessoa queria ir.
        assertFalse(SideGesturePolicy.assume(100f, 100f, SLOP));
    }

    @Test public void arrastoHorizontalParaOsDoisLadosAssume() {
        // Ambidestro: o comprimento é medido no valor absoluto do deslocamento.
        assertTrue(SideGesturePolicy.assume(-200f, 10f, SLOP));
        assertTrue(SideGesturePolicy.assume(200f, -10f, SLOP));
    }

    @Test public void arrastoAteOMesmoDoSlopNaoAssume() {
        // Abaixo do slop ainda é toque: um dedo tremendo abriria os recentes.
        assertFalse(SideGesturePolicy.assume(SLOP, 0f, SLOP));
    }

    @Test public void percursoE8PorCentoDaLargura() {
        assertEquals(1080f * 0.08f,
                SideGesturePolicy.percursoMinimo(LARGURA, DENSIDADE), 0.5f);
    }

    @Test public void percursoTemPisoDe36Dp() {
        // Tela estreita: 8% dariam um arrasto curto demais para ser de propósito.
        float estreito = 360f * DENSIDADE; // ~360dp de largura
        assertEquals(36f * DENSIDADE, SideGesturePolicy.percursoMinimo(estreito, DENSIDADE), 0.5f);
    }

    @Test public void oPisoNaoMandaNaTelaNormal() {
        // No aparelho de teste 8% (86px) vale mais que 36dp (78px): manda a
        // porcentagem, não o piso.
        assertEquals(LARGURA * 0.08f,
                SideGesturePolicy.percursoMinimo(LARGURA, DENSIDADE), 0.5f);
    }

    @Test public void soDisparaAcimaDoPercurso() {
        float minimo = SideGesturePolicy.percursoMinimo(LARGURA, DENSIDADE);
        assertFalse(SideGesturePolicy.dispara(minimo - 1f, minimo));
        assertTrue(SideGesturePolicy.dispara(minimo, minimo));
        assertTrue(SideGesturePolicy.dispara(minimo + 50f, minimo));
    }

    @Test public void percorrePeloValorAbsolutoDoDeslocamento() {
        // Arrastar para a esquerda também acumula percurso, como o da direita.
        float minimo = SideGesturePolicy.percursoMinimo(LARGURA, DENSIDADE);
        assertTrue(SideGesturePolicy.dispara(Math.abs(-200f), minimo));
    }

    @Test public void oGestoDaTelaValeForaDasLinhas() {
        // Vazio de cima, margens, rodapé: não há app ali, o gesto fecha a tela.
        assertTrue(SideGesturePolicy.oGestoDaTelaVale(false));
    }

    @Test public void sobreUmaLinhaOArrastoNAoFechaATela() {
        // Arrasto em cima de um app é do app: ele sai da lista. Se a tela
        // fechasse também, apagar nem usaria o limiar de 8%.
        assertFalse(SideGesturePolicy.oGestoDaTelaVale(true));
    }

    @Test public void voltarAoPontoDePartidaCancelaOgesto() {
        // Arrastou para a direita e passou para a esquerda da origem: cancela.
        assertFalse(SideGesturePolicy.inverteu(0f, true));
        assertTrue(SideGesturePolicy.inverteu(-1f, true));
        assertFalse(SideGesturePolicy.inverteu(1f, true));

        // O mesmo para a esquerda e para as direções verticais.
        assertFalse(SideGesturePolicy.inverteu(0f, false));
        assertTrue(SideGesturePolicy.inverteu(1f, false));
        assertFalse(SideGesturePolicy.inverteu(-1f, false));
    }

    @Test public void oDeslocamentoAtualMandaNoDisparo() {
        // O percurso máximo já passou do limiar, mas o dedo voltou: soltar ali
        // não pode abrir a tela.
        float minimo = SideGesturePolicy.percursoMinimo(LARGURA, DENSIDADE);
        float atual = minimo * 0.4f;
        assertFalse(SideGesturePolicy.dispara(atual, minimo));
        assertTrue(SideGesturePolicy.dispara(minimo, minimo));
    }
}
