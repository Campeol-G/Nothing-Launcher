package com.minimal.launcher;

/**
 * As faixas de borda que não pertencem ao gesto da tela: o topo é da gaveta de
 * notificações para baixo, e as laterais abrem a busca nos recentes mesmo com a
 * lista rolável. A conta fica fora da View para poder ser testada sem aparelho.
 */
public final class EdgeGesturePolicy {

    /** Fração da altura/largura usada nas faixas de borda. */
    private static final float BORDER_FRACTION = 0.08f;

    /** Piso em dp: em tela pequena, 8% dariam uma faixa fina demais. */
    private static final int FLOOR_DP = 24;

    private EdgeGesturePolicy() {
    }

    /** Altura da faixa superior, em px, onde o arrasto para baixo é do sistema. */
    public static int topExclusionPx(int heightPx, float density) {
        return zonePx(heightPx, density);
    }

    /** Largura de cada faixa lateral, em px, onde subir abre a busca. */
    public static int sideZonePx(int widthPx, float density) {
        return zonePx(widthPx, density);
    }

    private static int zonePx(int sizePx, float density) {
        int floor = Math.round(FLOOR_DP * Math.max(0f, density));
        int fraction = Math.round(Math.max(0, sizePx) * BORDER_FRACTION);
        return Math.max(floor, fraction);
    }

    /** O toque nasceu na faixa superior? */
    public static boolean startsInTopExclusion(float rawY, int heightPx, float density) {
        if (heightPx <= 0) {
            return false;
        }
        return rawY < topExclusionPx(heightPx, density);
    }

    /** O toque nasceu em uma das faixas laterais? */
    public static boolean startsInSideZone(float rawX, int widthPx, float density) {
        if (widthPx <= 0) {
            return false;
        }
        int zone = sideZonePx(widthPx, density);
        return rawX < zone || rawX > widthPx - zone;
    }

    /**
     * A direção do gesto pertence a uma faixa do sistema? O topo só bloqueia
     * para baixo; a borda inferior só bloqueia para cima.
     */
    public static boolean systemZoneBlocks(int direction,
                                           boolean startedInTop,
                                           boolean startedInBottom) {
        if (direction == EdgeGestureLayout.DIRECTION_UP) {
            return startedInBottom;
        }
        if (direction == EdgeGestureLayout.DIRECTION_DOWN) {
            return startedInTop;
        }
        return false;
    }
}
