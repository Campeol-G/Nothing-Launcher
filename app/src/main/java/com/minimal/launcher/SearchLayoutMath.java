package com.minimal.launcher;

/**
 * Onde o resultado único da busca fica na área que sobra entre a barra e o
 * teclado. O centro da tela é o alvo; o teclado manda quando não há espaço.
 *
 * O bloco visível é centralizado pelo layout dentro de uma área de conteúdo.
 * A translação abaixo é o ajuste fino; quando o conteúdo não cabe, a área de
 * conteúdo cresce e o ScrollView assume, sem translação.
 */
public final class SearchLayoutMath {

    private SearchLayoutMath() {
    }

    public static final class Placement {
        /** Altura mínima da área de conteúdo, em px. */
        public final int viewHeight;
        /** Deslocamento vertical do bloco visível, em px. */
        public final float translationY;
        /** O conteúdo passou da área visível e precisa rolar? */
        public final boolean scrolls;
        /** Centro final do bloco, em px, relativo ao topo da janela. */
        public final int centerY;

        Placement(int viewHeight, float translationY, boolean scrolls, int centerY) {
            this.viewHeight = viewHeight;
            this.translationY = translationY;
            this.scrolls = scrolls;
            this.centerY = centerY;
        }
    }

    /**
     * @param availableTop    topo da área útil, já abaixo da barra de busca.
     * @param availableBottom fim da área útil, já acima do teclado.
     * @param contentHeight   altura do bloco visível (resultado ou dica).
     * @param screenCenterY   centro da janela, o alvo preferido.
     * @param marginPx        respiro mínimo do topo e do teclado.
     */
    public static Placement place(int availableTop,
                                  int availableBottom,
                                  int contentHeight,
                                  int screenCenterY,
                                  int marginPx) {
        int available = Math.max(0, availableBottom - availableTop);
        int height = Math.max(0, contentHeight);
        int margin = Math.max(0, marginPx);
        int withMargins = height + 2 * margin;
        boolean scrolls = withMargins > available;
        int viewHeight = Math.max(available, withMargins);

        int centerY;
        if (scrolls) {
            // Sem espaço para centralizar: começa no respiro do topo e o
            // ScrollView deixa o resto acessível.
            centerY = availableTop + margin + height / 2;
        } else {
            int minCenter = availableTop + margin + height / 2;
            int maxCenter = availableBottom - margin - height / 2;
            centerY = Math.max(minCenter, Math.min(maxCenter, screenCenterY));
        }

        // O bloco é centralizado na área de conteúdo; a translação o leva do
        // centro dessa área até o centro desejado.
        float currentCenter = availableTop + viewHeight / 2f;
        return new Placement(viewHeight, centerY - currentCenter, scrolls, centerY);
    }
}
