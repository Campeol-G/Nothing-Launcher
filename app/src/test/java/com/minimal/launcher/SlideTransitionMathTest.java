package com.minimal.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * A conta do pager de duas telas. O sinal errado aqui aparece como a tela de
 * destino entrando pelo mesmo lado da atual, e é difícil de enxergar no código.
 */
public class SlideTransitionMathTest {

    private static final float SIZE = 1000f;

    @Test
    public void dedoParaADireitaEmpurraATelaParaADireita() {
        assertEquals(250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_RIGHT, 250f), 0f);
        // O destino entra pela esquerda: começa em -1000 e chega a 0.
        assertEquals(-750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_RIGHT, 250f, SIZE), 0f);
    }

    @Test
    public void dedoParaAEsquerdaEmpurraATelaParaAEsquerda() {
        assertEquals(-250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_LEFT, 250f), 0f);
        // O destino entra pela direita: começa em +1000 e chega a 0.
        assertEquals(750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_LEFT, 250f, SIZE), 0f);
    }

    @Test
    public void dedoParaCimaEmpurraATelaParaCima() {
        assertEquals(-250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_UP, 250f), 0f);
        // O destino entra por baixo: começa em +1000 e chega a 0.
        assertEquals(750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_UP, 250f, SIZE), 0f);
    }

    @Test
    public void dedoParaBaixoEmpurraATelaParaBaixo() {
        assertEquals(250f,
                SlideTransitionMath.currentTranslation(EdgeGestureLayout.DIRECTION_DOWN, 250f), 0f);
        // O destino entra por cima: começa em -1000 e chega a 0.
        assertEquals(-750f,
                SlideTransitionMath.previewTranslation(
                        EdgeGestureLayout.DIRECTION_DOWN, 250f, SIZE), 0f);
    }

    @Test
    public void noFimOAtualSaiuEDestinoEstaNoLugar() {
        assertEquals(SIZE, SlideTransitionMath.currentTranslation(
                EdgeGestureLayout.DIRECTION_RIGHT, SIZE), 0f);
        assertEquals(0f, SlideTransitionMath.previewTranslation(
                EdgeGestureLayout.DIRECTION_RIGHT, SIZE, SIZE), 0f);

        assertEquals(-SIZE, SlideTransitionMath.currentTranslation(
                EdgeGestureLayout.DIRECTION_UP, SIZE), 0f);
        assertEquals(0f, SlideTransitionMath.previewTranslation(
                EdgeGestureLayout.DIRECTION_UP, SIZE, SIZE), 0f);
    }

    @Test
    public void velocidadeDaMolaSegueOSentidoDaTela() {
        assertEquals(800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_RIGHT, 800f), 0f);
        assertEquals(-800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_LEFT, 800f), 0f);
        assertEquals(-800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_UP, 800f), 0f);
        assertEquals(800f, SlideTransitionMath.signedVelocity(
                EdgeGestureLayout.DIRECTION_DOWN, 800f), 0f);
    }
}
