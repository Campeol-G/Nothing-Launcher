package com.minimal.launcher;

/**
 * O sinal do pager: a tela atual sai na direção do dedo e a de destino entra
 * pelo lado oposto. Sem Android dentro para poder testar as quatro direções.
 */
public final class SlideTransitionMath {

    private SlideTransitionMath() {
    }

    /** Tradução da tela atual, em px, para a direção do dedo. */
    public static float currentTranslation(int direction, float distance) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return distance;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return -distance;
            default:
                return 0f;
        }
    }

    /**
     * Tradução do preview, em px. Ele começa fora da tela do lado oposto e
     * chega a zero quando {@code distance == size}.
     */
    public static float previewTranslation(int direction, float distance, float size) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return distance - size;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return size - distance;
            default:
                return 0f;
        }
    }

    /**
     * A velocidade de soltura no sinal do eixo da tela, para a mola. A entrada
     * é sempre positiva, no sentido do gesto; a tela atual e o preview andam
     * juntos para o mesmo lado.
     */
    public static float signedVelocity(int direction, float velocity) {
        switch (direction) {
            case EdgeGestureLayout.DIRECTION_RIGHT:
            case EdgeGestureLayout.DIRECTION_DOWN:
                return velocity;
            case EdgeGestureLayout.DIRECTION_LEFT:
            case EdgeGestureLayout.DIRECTION_UP:
                return -velocity;
            default:
                return 0f;
        }
    }
}
