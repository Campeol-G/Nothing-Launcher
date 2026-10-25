package com.minimal.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * A velocidade crua do VelocityTracker tem o sinal do eixo, não o do gesto.
 * Esta conta isola o sinal para a mola não puxar a tela para trás.
 */
public class GestureVelocityTest {

    @Test public void subirAproveitaVelocidadeNegativa() {
        assertEquals(2400f, GestureVelocity.alongDirection(
                -2400f, EdgeGestureLayout.DIRECTION_UP), 0.01f);
    }

    @Test public void descerAproveitaVelocidadePositiva() {
        assertEquals(1800f, GestureVelocity.alongDirection(
                1800f, EdgeGestureLayout.DIRECTION_DOWN), 0.01f);
    }

    @Test public void esquerdaAproveitaVelocidadeNegativa() {
        assertEquals(1200f, GestureVelocity.alongDirection(
                -1200f, EdgeGestureLayout.DIRECTION_LEFT), 0.01f);
    }

    @Test public void direitaAproveitaVelocidadePositiva() {
        assertEquals(1200f, GestureVelocity.alongDirection(
                1200f, EdgeGestureLayout.DIRECTION_RIGHT), 0.01f);
    }

    @Test public void soltarContraADirecaoNaoEmpurraATela() {
        assertEquals(0f, GestureVelocity.alongDirection(
                900f, EdgeGestureLayout.DIRECTION_UP), 0.01f);
        assertEquals(0f, GestureVelocity.alongDirection(
                -900f, EdgeGestureLayout.DIRECTION_DOWN), 0.01f);
    }

    @Test public void direcaoDesconhecidaNaoTemVelocidade() {
        assertEquals(0f, GestureVelocity.alongDirection(1000f, 0), 0.01f);
    }
}
