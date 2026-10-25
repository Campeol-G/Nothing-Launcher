package com.minimal.launcher;

/**
 * A velocidade de soltura no sentido do gesto, em px/s. O VelocityTracker
 * devolve o sinal do eixo (para cima é negativo); a mola espera o sentido em
 * que a tela vai andar. Soltar contra a direção vale zero, nunca um empurrão
 * para trás.
 */
public final class GestureVelocity {

    private GestureVelocity() {
    }

    public static float alongDirection(float rawVelocity, int direction) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return Math.max(0f, rawVelocity);
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return Math.max(0f, -rawVelocity);
            default:
                return 0f;
        }
    }
}
