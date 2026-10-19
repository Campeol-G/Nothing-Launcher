package com.minimal.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Resolve o conflito entre rolar uma lista e abrir outra tela com o mesmo gesto:
 * a lista cabe → vale em qualquer lugar; rola → dentro dela só rola, e na
 * beirada assume. O portão é reavaliado a cada MOVE, não no onFling do detector.
 */
public class EdgeGestureLayout extends FrameLayout {

    public static final int DIRECTION_UP = 1;
    public static final int DIRECTION_DOWN = -1;
    public static final int DIRECTION_LEFT = 2;
    public static final int DIRECTION_RIGHT = -2;

    public interface OnEdgeGestureListener {
        void onEdgeGesture();
    }

    /** O arrasto horizontal: para a direita, a tela entra pela esquerda. */
    public interface OnSideGestureListener {
        /**
         * @param direction DIRECTION_RIGHT quando o dedo foi para a direita,
         *                  DIRECTION_LEFT para a esquerda.
         */
        void onSideGesture(int direction);
    }

    /**
     * O app que fica com o arrasto lateral quando o toque nasce em cima dele.
     * A regra é de SideGesturePolicy.oGestoDaTelaVale(boolean).
     */
    public interface SideGestureBlocker {
        /**
         * @param rawX coordenada absoluta do toque, como vem no MotionEvent.
         * @param rawY idem.
         * @return true quando há um app sob o dedo, e o arrasto é dele.
         */
        boolean temAppEm(float rawX, float rawY);
    }

    private int direction = DIRECTION_UP;
    @Nullable
    private View scrollChild;
    @Nullable
    private OnEdgeGestureListener edgeListener;

    /**
     * O arrasto horizontal: em qualquer lugar da tela e para os dois lados.
     * Ambidestro por escolha — a faixa de 48dp na borda servia só a mão
     * configurada. O vertical exige |dy| > |dx| e o horizontal o contrário.
     */
    @Nullable
    private OnSideGestureListener sideListener;

    /**
     * Quem diz se um ponto da tela pertence a um app: sem isto os recentes não
     * podem recusar o arrasto só nas linhas, onde ele apaga o app em vez de
     * fechar a tela.
     */
    @Nullable
    private SideGestureBlocker sideBlocker;

    /**
     * O toque nasceu em cima de uma linha? Então o arrasto é da linha. Decidido
     * no DOWN e guardado até o fim, porque o dono vem de onde o dedo partiu;
     * reavaliar no MOVE faria a linha sumir assim que ele sai dela.
     */
    private boolean sideBlocked;

    // Estado do gesto horizontal em andamento.
    private boolean sideTracking;
    private float sideTravel;
    private float sideStartX;
    private float sideStartY;
    /** Para que lado o dedo foi. É o que manda na animação de entrada e de saída. */
    private int sideDragDirection = DIRECTION_RIGHT;
    @Nullable
    private Runnable doubleTapListener;

    /**
     * Faixa da borda inferior onde o gesto deste layout não vale: para cima, ela
     * pertence ao sistema, e buscar e trocar de app seriam o mesmo gesto. Para
     * descer não há disputa. O valor vem do inset: o gesto ou a barra.
     */
    private int bottomGestureExclusionPx;

    private final float touchSlop;
    private final Rect childBounds = new Rect();
    private GestureDetector doubleTapDetector;

    // Estado do gesto em andamento.
    private boolean tracking;
    private boolean shouldIntercept;
    private boolean inChildAtDown;
    private boolean startedInSystemGestureZone;
    private float downX;
    private float downY;
    private float travel;
    private float lastSignedTravel;
    private float gateOpenedAtTravel;
    private float minTravelPx;

    public EdgeGestureLayout(@NonNull Context context) {
        this(context, null);
    }

    public EdgeGestureLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        touchSlop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
        reset();
    }

    /**
     * @param direction DIRECTION_UP abre a busca, DIRECTION_DOWN fecha a tela.
     * @param scrollChild a lista que disputa o gesto, ou null se não houver.
     * @param listener o que fazer quando o gesto for aceito.
     */
    public void setEdgeGesture(int direction,
                              @Nullable View scrollChild,
                              @NonNull OnEdgeGestureListener listener) {
        this.direction = direction;
        this.scrollChild = scrollChild;
        this.edgeListener = listener;
    }

    /**
     * Liga (ou desliga) o arrasto horizontal. Não recebe direção porque não é
     * preciso para decidir: vale nos dois sentidos.
     *
     * @param listener o que fazer quando o gesto é aceito; null desliga.
     */
    public void setSideGesture(@Nullable OnSideGestureListener listener) {
        this.sideListener = listener;
        if (listener == null) {
            resetSide();
        }
    }

    /** Só os recentes ligam isto; nas outras, null, e vale em todo lugar. */
    public void setSideGestureBlocker(@Nullable SideGestureBlocker blocker) {
        this.sideBlocker = blocker;
    }

    /** Altura da faixa inferior onde o gesto não vale, em px. */
    public void setBottomGestureExclusion(int pixels) {
        bottomGestureExclusionPx = Math.max(0, pixels);
    }

    public void setOnDoubleTapListener(@Nullable Runnable listener) {
        doubleTapListener = listener;
        doubleTapDetector = listener == null ? null : new GestureDetector(
                getContext(),
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(@NonNull MotionEvent event) {
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(@NonNull MotionEvent event) {
                        doubleTapListener.run();
                        return true;
                    }
                });
    }

    private void resetSide() {
        sideTracking = false;
        sideBlocked = false;
        sideTravel = 0f;
        sideStartX = 0f;
        sideStartY = 0f;
    }

    private void reset() {
        resetSide();
        tracking = false;
        shouldIntercept = false;
        inChildAtDown = false;
        startedInSystemGestureZone = false;
        travel = 0f;
        lastSignedTravel = 0f;
        gateOpenedAtTravel = -1f;
        minTravelPx = 0f;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (doubleTapDetector != null) {
            doubleTapDetector.onTouchEvent(event);
        }
        shouldIntercept = observe(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return shouldIntercept;
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        if (tracking) {
            return true;
        }
        boolean handled = super.onTouchEvent(event);
        // Sem isso o gesto para baixo nunca começa: o DOWN sai não tratado e o sistema para de entregar os eventos. Para cima, a lista o segura.
        if (handled || event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        // Sem tracking, devolve o default: permite o toque longo na área vazia. performClick não é chamado: clique simples ali não faz nada.
        return false;
    }

    /**
     * Máquina de estados: devolve se este evento deve assumir o gesto. O braço
     * horizontal é consultado antes do vertical em todo MOVE.
     */
    private boolean observe(MotionEvent event) {
        if (sideListener != null) {
            boolean taken = observeSide(event);
            if (taken) {
                return true;
            }
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                travel = 0f;
                lastSignedTravel = 0f;
                tracking = false;
                inChildAtDown = isInsideScrollChild(downX, downY);
                startedInSystemGestureZone = startsInBottomGestureExclusion(downY);
                minTravelPx = computeMinTravel();
                gateOpenedAtTravel = gateIsOpen() ? 0f : -1f;
                return false;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getRawX() - downX;
                float dy = event.getRawY() - downY;
                // Positivo significa "a favor" do gesto escolhido.
                float signed = direction == DIRECTION_UP ? -dy : dy;
                float previousTravel = lastSignedTravel;
                lastSignedTravel = signed;

                if (!tracking) {
                    // Gesto claramente horizontal pertence à lista, não a nós.
                    if (Math.abs(dy) < Math.abs(dx) * 1.2f) {
                        return false;
                    }
                    if (signed > touchSlop && gateIsOpen()) {
                        // O portão abriu agora: o trabalho extra é medido daqui.
                        gateOpenedAtTravel = Math.max(previousTravel, 0f);
                        tracking = true;
                        travel = signed;
                        return true;
                    }
                    return false;
                }

                travel = Math.max(travel, signed);
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean fire = tracking
                        && gateIsOpen()
                        && travel - Math.max(gateOpenedAtTravel, 0f) >= minTravelPx;
                reset();
                if (fire && edgeListener != null) {
                    edgeListener.onEdgeGesture();
                }
                return false;
            }

            case MotionEvent.ACTION_POINTER_DOWN:
                // Segunda unha: cancela, para não ter de tratar pinça.
                reset();
                return false;

            default:
                return tracking;
        }
    }

    /**
     * O braço horizontal. Devolve true quando este evento pertence a ele. As
     * decisões vivem em SideGesturePolicy, pura e testada; aqui só entra ler o
     * evento, e no meio da tela o gesto não disputa com o voltar do sistema.
     */
    private boolean observeSide(MotionEvent event) {
        float width = getWidth() > 0 ? getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sideTracking = false;
                sideTravel = 0f;
                sideStartX = event.getRawX();
                sideStartY = event.getRawY();
                // Quem é o dono do arrasto se decide aqui, e vale até o dedo soltar.
                boolean haLinhaEmCima = sideBlocker != null
                        && sideBlocker.temAppEm(sideStartX, sideStartY);
                sideBlocked = !SideGesturePolicy.oGestoDaTelaVale(haLinhaEmCima);
                return false;

            case MotionEvent.ACTION_MOVE: {
                if (sideBlocked) {
                    // A linha ficou com o gesto. Devolver false deixa o arrasto chegar nela intacto, com o ACTION_DOWN já repassado por super.
                    return false;
                }
                float dx = event.getRawX() - sideStartX;
                if (sideTracking) {
                    // O percurso é o maior |dx| já percorrido: é o que torna o gesto ambidestro, pois arrastar para trás também conta.
                    float andado = SideGesturePolicy.percorreu(dx);
                    if (andado > sideTravel) {
                        sideTravel = andado;
                    }
                    return true;
                }
                float dy = event.getRawY() - sideStartY;
                if (!SideGesturePolicy.assume(dx, dy, touchSlop)) {
                    return false;
                }
                sideTracking = true;
                sideDragDirection = dx >= 0f ? DIRECTION_RIGHT : DIRECTION_LEFT;
                sideTravel = SideGesturePolicy.percorreu(dx);
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean fire = sideTracking
                        && SideGesturePolicy.dispara(sideTravel, sideMinTravel(width));
                int arrastouPara = sideDragDirection;
                resetSide();
                if (fire) {
                    sideListener.onSideGesture(arrastouPara);
                }
                return false;
            }

            case MotionEvent.ACTION_POINTER_DOWN:
                // Segunda unha cancela o gesto, como no vertical.
                resetSide();
                return false;

            default:
                return sideTracking;
        }
    }

    /** Percurso mínimo do gesto horizontal, em px. Quem decide é a política. */
    private float sideMinTravel(float width) {
        return SideGesturePolicy.percursoMinimo(
                width, getResources().getDisplayMetrics().density);
    }

    private boolean isInsideScrollChild(float rawX, float rawY) {
        if (scrollChild == null) {
            return false;
        }
        if (!scrollChild.getGlobalVisibleRect(childBounds)) {
            return false;
        }
        return childBounds.contains((int) rawX, (int) rawY);
    }

    /** O toque começou na faixa inferior que pertence ao sistema? */
    private boolean startsInBottomGestureExclusion(float rawY) {
        if (direction != DIRECTION_UP || bottomGestureExclusionPx <= 0) {
            // Quem fecha a tela arrasta para baixo, e para baixo a borda inferior pertence apenas ao app.
            return false;
        }
        float height = getHeight() > 0
                ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        // A faixa é medida a partir da borda de baixo: a janela é edge-to-edge, então a própria tela é a referência.
        return rawY > height - bottomGestureExclusionPx;
    }

    /** O portão. Fechado significa "a lista precisa do gesto agora". */
    private boolean gateIsOpen() {
        if (startedInSystemGestureZone) {
            // Nasceu na faixa do sistema: o app não disputa aquele gesto.
            return false;
        }
        if (scrollChild == null) {
            return true;
        }
        boolean canScrollUp = scrollChild.canScrollVertically(-1);
        boolean canScrollDown = scrollChild.canScrollVertically(1);

        if (!canScrollUp && !canScrollDown) {
            // Coube inteira: o gesto vale em qualquer lugar da tela.
            return true;
        }
        if (!inChildAtDown) {
            return true;
        }
        // Dentro de uma lista rolável: só na beirada.
        return direction == DIRECTION_UP ? !canScrollDown : !canScrollUp;
    }

    /**
     * Distância mínima para o gesto valer. Fechar é gesto curto e comum, com o
     * dedo já indo embora; abrir a busca compete com o polegar rolando a lista.
     * Daí a assimetria: 48dp e 5% para descer, 96dp e 8% para subir.
     */
    private float computeMinTravel() {
        float height = getHeight() > 0
                ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        float density = getResources().getDisplayMetrics().density;
        boolean up = direction == DIRECTION_UP;
        float fromHeight = height * (up ? 0.08f : 0.05f);
        float floorDp = up ? 96f : 48f;
        return Math.max(floorDp * density, fromHeight);
    }
}