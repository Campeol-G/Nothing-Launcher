package com.minimal.launcher;

import androidx.annotation.NonNull;

/**
 * As três decisões do arrasto horizontal, sem Android dentro: aritmética de
 * deslocamento, testável. Viviam na EdgeGestureLayout, onde não há como
 * testá-las, e o erro delas aparece como a lista não rolando.
 */
public final class SideGesturePolicy {

    private SideGesturePolicy() {
    }

    /**
     * Trava de eixo, a mesma do arrasto vertical. Arrasto diagonal não diz de
     * que lado ir, e errar aqui custa caro: na direção errada abre a tela errada.
     */
    public static final float AXIS_LOCK = 1.2f;

    /**
     * Fração da largura que o arrasto precisa percorrer. Medida na largura, e
     * não na altura: o gesto corre de lado. Foi 18% e era longo demais.
     */
    public static final float WIDTH_FRACTION = 0.08f;

    /**
     * Piso do percurso, em dp. Só protege a tela estreita, onde 8% dariam um
     * arrasto curto demais para acertar de propósito.
     */
    public static final int FLOOR_DP = 36;

    /**
     * Este deslocamento assume o gesto? A trava de eixo é a mesma do arrasto
     * vertical: diagonal não diz de que lado ir, e errar abre a tela errada.
     *
     * @param dx deslocamento horizontal desde o toque, com o sinal de quem manda.
     * @param dy deslocamento vertical desde o toque.
     * @param touchSlop o quanto o dedo anda antes de o sistema chamar de arrasto.
     */
    public static boolean assume(float dx, float dy, float touchSlop) {
        if (Math.abs(dx) < Math.abs(dy) * AXIS_LOCK) {
            return false;
        }
        return Math.abs(dx) > touchSlop;
    }

    /**
     * O arrasto percorrido chega a valer? Só distância, nunca velocidade:
     * soltar com força dispara o gesto sem querer, e o gesto errado é pior que
     * o atrasado.
     *
     * @param travel o maior deslocamento horizontal já percorrido, em módulo.
     */
    public static boolean dispara(float travel, float minTravelPx) {
        return travel >= minTravelPx;
    }

    /** O percurso mínimo em px, dado o tamanho da tela e a densidade. */
    public static float percursoMinimo(float widthPx, float density) {
        return Math.max(FLOOR_DP * density, widthPx * WIDTH_FRACTION);
    }

    /**
     * O quanto o dedo andou, em módulo. É o que faz o gesto ser ambidestro:
     * arrastar para a esquerda acumula o mesmo percurso da direita.
     */
    public static float percorreu(float dx) {
        return Math.abs(dx);
    }

    /**
     * O dedo voltou até o ponto de partida ou passou dele? Cruzar a origem é o
     * que cancela o gesto: a pessoa pediu para voltar, não para abrir o outro
     * lado no mesmo toque.
     *
     * @param delta deslocamento desde o ponto em que o gesto assumiu.
     * @param sentidoPositivo true quando a direção escolhida foi para a direita
     *                        ou para baixo.
     */
    public static boolean inverteu(float delta, boolean sentidoPositivo) {
        return sentidoPositivo ? delta < 0f : delta > 0f;
    }

    /**
     * O arrasto lateral fecha a tela, ou é de uma linha que nasceu debaixo dele?
     * Nos recentes o mesmo arrasto significa duas coisas: sobre um app ele
     * tira o app da lista, fora dos apps ele fecha a tela.
     *
     * @param nasceuEmLinha o toque partiu de cima de uma linha da lista.
     */
    public static boolean oGestoDaTelaVale(boolean nasceuEmLinha) {
        // Com a linha dona do gesto, o limiar de percurso nem entra: apagar é gesto curto.
        return !nasceuEmLinha;
    }

    /** O texto do módulo serve só para deixar o vínculo explícito no leitor. */
    @NonNull
    @Override
    public String toString() {
        return "SideGesturePolicy{" + WIDTH_FRACTION + " da largura, piso " + FLOOR_DP + "dp}";
    }
}