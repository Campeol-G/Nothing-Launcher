package com.minimal.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Resolve o conflito entre rolar uma lista e abrir outra tela com o mesmo gesto:
 * a lista cabe → vale em qualquer lugar; rola → dentro dela só rola, e na
 * beirada assume. O portão é reavaliado a cada MOVE.
 *
 * O deslocamento é o atual, não o maior já percorrido: voltar o dedo tem que
 * voltar a tela. Cruzar a origem cancela e trava o eixo até soltar, para o
 * gesto não rearmar sozinho no meio do toque.
 */
public class EdgeGestureLayout extends FrameLayout {

    public static final int DIRECTION_UP = 1;
    public static final int DIRECTION_DOWN = -1;
    public static final int DIRECTION_LEFT = 2;
    public static final int DIRECTION_RIGHT = -2;

    /** O que a tela faz com o arrasto. Distância em px, já sem sinal. */
    public interface OnGestureListener {
        default void onGestureStart(int direction) {
        }

        default void onGestureProgress(float distance, int direction) {
        }

        default void onGestureCancel(int direction) {
        }

        default void onGestureComplete(int direction) {
        }

        /**
         * O gesto completou e a tela vai abrir. A velocidade é a de soltura no
         * sentido do gesto, em px/s; quem não usa a mola pode ignorar.
         */
        default void onGestureComplete(int direction, float velocity) {
            onGestureComplete(direction);
        }

        /** Para quem só quer agir no fim, sem acompanhar o dedo. */
        @NonNull
        static OnGestureListener simple(@NonNull Runnable action) {
            return new OnGestureListener() {
                @Override
                public void onGestureComplete(int direction) {
                    action.run();
                }
            };
        }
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

    private enum Axis {NONE, HORIZONTAL, VERTICAL}

    // Configuração vertical.
    private boolean verticalEnabled;
    private boolean allowUp;
    private boolean allowDown;
    @Nullable
    private View scrollChild;
    @Nullable
    private OnGestureListener verticalListener;

    // Configuração horizontal.
    private boolean sideEnabled;
    private boolean allowLeft;
    private boolean allowRight;
    @Nullable
    private OnGestureListener sideListener;
    @Nullable
    private SideGestureBlocker sideBlocker;

    /** O toque nasceu em cima de uma linha? Decidido no DOWN e vale até soltar. */
    private boolean sideBlocked;

    /**
     * O eixo do toque. Uma vez escolhido, o outro não assume mais até o UP:
     * sem isso um arrasto horizontal cancelado virava vertical no mesmo toque.
     */
    private Axis axis = Axis.NONE;
    private boolean tracking;
    private boolean ownsTouch;
    private boolean cancelled;
    private int gestureDirection;
    private float gestureDistance;
    private float gestureMinTravelPx;
    private float anchorX;
    private float anchorY;
    private boolean verticalGateWasClosed;

    private boolean shouldIntercept;
    private float downX;
    private float downY;
    private boolean inChildAtDown;
    private boolean startedInSystemGestureZone;
    private boolean startedInTopExclusion;
    private boolean startedInSideZone;

    @Nullable
    private Runnable doubleTapListener;
    private final float touchSlop;
    private final int maxFlingVelocity;
    private final Rect childBounds = new Rect();
    private GestureDetector doubleTapDetector;
    @Nullable
    private VelocityTracker velocityTracker;

    /**
     * Faixa da borda inferior onde o gesto para cima pertence ao sistema. Para
     * descer não há disputa: a faixa só bloqueia a direção de subida.
     */
    private int bottomGestureExclusionPx;

    /**
     * Só os recentes ligam isto: subir a partir das beiradas abre a busca mesmo
     * com a lista rolável. No centro, a lista continua dona do arrasto.
     */
    private boolean sideZoneOpensUp;

    public EdgeGestureLayout(@NonNull Context context) {
        this(context, null);
    }

    public EdgeGestureLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        maxFlingVelocity = ViewConfiguration.get(context).getScaledMaximumFlingVelocity();
        resetState();
    }

    /**
     * Liga o gesto vertical. As duas direções podem ser permitidas ao mesmo
     * tempo; a que o dedo tomar primeiro manda no toque.
     *
     * @param scrollChild a lista que disputa o gesto, ou null se não houver.
     * @param listener    o que fazer durante e no fim do gesto; null desliga.
     */
    public void setVerticalGesture(boolean allowUp, boolean allowDown,
                                   @Nullable View scrollChild,
                                   @Nullable OnGestureListener listener) {
        this.allowUp = allowUp;
        this.allowDown = allowDown;
        this.verticalEnabled = allowUp || allowDown;
        this.scrollChild = scrollChild;
        this.verticalListener = listener;
    }

    /**
     * Compatibilidade com as telas que só fecham numa direção. A busca segue
     * usando isto para descer.
     */
    public void setEdgeGesture(int direction,
                               @Nullable View scrollChild,
                               @NonNull OnGestureListener listener) {
        setVerticalGesture(direction == DIRECTION_UP, direction == DIRECTION_DOWN,
                scrollChild, listener);
    }

    /**
     * Liga o arrasto horizontal. As direções são independentes: a preferência
     * das configurações escolhe esquerda, direita ou as duas.
     */
    public void setSideGesture(boolean allowLeft, boolean allowRight,
                               @Nullable OnGestureListener listener) {
        this.allowLeft = allowLeft;
        this.allowRight = allowRight;
        this.sideEnabled = listener != null && (allowLeft || allowRight);
        this.sideListener = listener;
    }

    /** Só os recentes ligam isto; nas outras, null, e vale em todo lugar. */
    public void setSideGestureBlocker(@Nullable SideGestureBlocker blocker) {
        this.sideBlocker = blocker;
    }

    /** Altura da faixa inferior onde o gesto para cima não vale, em px. */
    public void setBottomGestureExclusion(int pixels) {
        bottomGestureExclusionPx = Math.max(0, pixels);
    }

    /**
     * Liga a faixa lateral de subida. Só os recentes usam: no centro a lista
     * rola; nas beiradas o arrasto para cima abre a busca mesmo com a lista
     * rolável. A faixa é a de {@link EdgeGesturePolicy#sideZonePx(int, float)}.
     */
    public void setSideZoneOpensUp(boolean enabled) {
        sideZoneOpensUp = enabled;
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

    /** Limpa o estado de um toque sem disparar callback. Usado no onResume. */
    public void resetGesture() {
        resetState();
        shouldIntercept = false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        VelocityTracker tracker = velocityTracker;
        if (tracker == null) {
            tracker = VelocityTracker.obtain();
            velocityTracker = tracker;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            tracker.clear();
        }
        tracker.addMovement(event);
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
        // Depois de assumir, o evento é nosso até o UP, mesmo que o gesto tenha
        // sido cancelado: devolver false no meio entregaria o resto à lista.
        if (ownsTouch || shouldIntercept) {
            return true;
        }
        boolean handled = super.onTouchEvent(event);
        // Sem isto o gesto para baixo nunca começa: o DOWN sai não tratado e o
        // sistema para de entregar os eventos. Para cima, a lista o segura.
        if (handled || event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        return false;
    }

    /** Máquina de estados: devolve se este evento deve assumir o toque. */
    private boolean observe(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                resetState();
                initDown(event);
                return false;

            case MotionEvent.ACTION_MOVE:
                return observeMove(event);

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean owned = ownsTouch;
                boolean released = event.getActionMasked() == MotionEvent.ACTION_UP;
                finishGesture(released, released ? releaseVelocity() : 0f);
                // O UP ainda precisa ser consumido por quem já era o dono.
                return owned;
            }

            case MotionEvent.ACTION_POINTER_DOWN:
                // Segunda unha: cancela, para não ter de tratar pinça. O eixo
                // fica travado até o UP para o gesto não recomeçar.
                if (tracking) {
                    cancelCurrent();
                    return true;
                }
                return ownsTouch;

            default:
                return ownsTouch;
        }
    }

    private void initDown(@NonNull MotionEvent event) {
        downX = event.getRawX();
        downY = event.getRawY();
        lastRawX = downX;
        lastRawY = downY;
        inChildAtDown = isInsideScrollChild(downX, downY);
        int width = getWidth() > 0 ? getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int height = getHeight() > 0 ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        float density = getResources().getDisplayMetrics().density;
        startedInTopExclusion = EdgeGesturePolicy.startsInTopExclusion(
                downY, height, density);
        startedInSideZone = sideZoneOpensUp
                && EdgeGesturePolicy.startsInSideZone(downX, width, density);
        startedInSystemGestureZone = startsInBottomGestureExclusion(downY);
        sideBlocked = sideBlocker != null && sideBlocker.temAppEm(downX, downY);
        verticalGateWasClosed = false;
    }

    private boolean observeMove(@NonNull MotionEvent event) {
        lastRawX = event.getRawX();
        lastRawY = event.getRawY();
        if (axis == Axis.HORIZONTAL) {
            if (!tracking) {
                return false;
            }
            updateHorizontal(event);
            return true;
        }
        if (axis == Axis.VERTICAL) {
            if (!tracking) {
                return false;
            }
            updateVertical(event);
            return true;
        }

        float dx = lastRawX - downX;
        float dy = lastRawY - downY;

        if (sideEnabled && SideGesturePolicy.assume(dx, dy, touchSlop)) {
            axis = Axis.HORIZONTAL;
            cancelLongPress();
            if (sideBlocked) {
                // A linha ficou com o gesto; o eixo trava para o vertical não
                // roubar o mesmo arrasto no meio.
                return false;
            }
            int direction = dx > 0f ? DIRECTION_RIGHT : DIRECTION_LEFT;
            if (!(direction == DIRECTION_RIGHT ? allowRight : allowLeft)) {
                return false;
            }
            beginGesture(Axis.HORIZONTAL, direction, dx, dy, false, sideMinTravel());
            return true;
        }

        if (!verticalEnabled) {
            return false;
        }
        // Diagonal não diz de que lado ir. O horizontal já tentou antes.
        if (Math.abs(dy) < Math.abs(dx) * SideGesturePolicy.AXIS_LOCK) {
            return false;
        }
        if (Math.abs(dy) <= touchSlop) {
            return false;
        }

        int direction = dy < 0f ? DIRECTION_UP : DIRECTION_DOWN;
        if (!(direction == DIRECTION_UP ? allowUp : allowDown)) {
            // Direção desligada: trava o eixo e deixa a lista rolar. Sem isto
            // o dedo podia inverter e abrir a tela que a pessoa desativou.
            axis = Axis.VERTICAL;
            cancelLongPress();
            return false;
        }
        if (!gateIsOpen(direction)) {
            // A lista está rolando. Não trava: numa MOVE seguinte ela chega na
            // beirada e o gesto assume dali em diante, sem pular a tela.
            verticalGateWasClosed = true;
            return false;
        }

        // O toque pode ter começado na raiz (área vazia): o toque longo dela
        // não pode disparar no meio do gesto.
        cancelLongPress();
        beginGesture(Axis.VERTICAL, direction, dx, dy, verticalGateWasClosed,
                verticalMinTravel(direction));
        return true;
    }

    /**
     * @param anchorAtCurrent true quando o gesto começou depois de a lista
     *                        rolar: a tela não pode pular o percurso já gasto.
     */
    private void beginGesture(@NonNull Axis newAxis, int direction,
                              float dx, float dy, boolean anchorAtCurrent,
                              float minTravelPx) {
        axis = newAxis;
        gestureDirection = direction;
        tracking = true;
        cancelled = false;
        ownsTouch = true;
        gestureMinTravelPx = minTravelPx;
        anchorX = anchorAtCurrent ? downX + dx : downX;
        anchorY = anchorAtCurrent ? downY + dy : downY;
        gestureDistance = 0f;

        OnGestureListener listener = listenerFor(newAxis);
        if (listener != null) {
            listener.onGestureStart(direction);
        }
        if (newAxis == Axis.HORIZONTAL) {
            updateHorizontal(null);
        } else {
            updateVertical(null);
        }
    }

    @Nullable
    private OnGestureListener listenerFor(@NonNull Axis forAxis) {
        return forAxis == Axis.HORIZONTAL ? sideListener : verticalListener;
    }

    /**
     * @param event null no MOVE que assumiu o gesto: os campos downX/anchor já
     *              dizem onde o dedo está.
     */
    private void updateHorizontal(@Nullable MotionEvent event) {
        float rawX = event != null ? event.getRawX() : lastRawX;
        float dx = rawX - anchorX;
        if (SideGesturePolicy.inverteu(dx, gestureDirection == DIRECTION_RIGHT)) {
            cancelCurrent();
            return;
        }
        gestureDistance = Math.abs(dx);
        notifyProgress();
    }

    private void updateVertical(@Nullable MotionEvent event) {
        float rawY = event != null ? event.getRawY() : lastRawY;
        float dy = rawY - anchorY;
        // Para cima o sentido é negativo; para baixo, positivo.
        boolean sentidoPositivo = gestureDirection == DIRECTION_DOWN;
        if (SideGesturePolicy.inverteu(dy, sentidoPositivo)) {
            cancelCurrent();
            return;
        }
        gestureDistance = Math.abs(dy);
        notifyProgress();
    }

    private void notifyProgress() {
        OnGestureListener listener = listenerFor(axis);
        if (listener != null) {
            listener.onGestureProgress(gestureDistance, gestureDirection);
        }
    }

    private void cancelCurrent() {
        if (!tracking) {
            return;
        }
        tracking = false;
        cancelled = true;
        OnGestureListener listener = listenerFor(axis);
        if (listener != null) {
            listener.onGestureCancel(gestureDirection);
        }
    }

    private void finishGesture(boolean allowComplete, float velocity) {
        boolean fire = allowComplete && tracking && !cancelled
                && gestureDistance >= gestureMinTravelPx;
        int direction = gestureDirection;
        Axis finishedAxis = axis;
        OnGestureListener listener = listenerFor(finishedAxis);

        if (fire) {
            if (listener != null) {
                listener.onGestureComplete(direction, velocity);
            }
        } else if (tracking) {
            if (listener != null) {
                listener.onGestureCancel(direction);
            }
        }
        resetState();
    }

    private void resetState() {
        axis = Axis.NONE;
        tracking = false;
        ownsTouch = false;
        cancelled = false;
        gestureDirection = 0;
        gestureDistance = 0f;
        gestureMinTravelPx = 0f;
        anchorX = 0f;
        anchorY = 0f;
        verticalGateWasClosed = false;
        inChildAtDown = false;
        startedInSystemGestureZone = false;
        startedInTopExclusion = false;
        startedInSideZone = false;
        sideBlocked = false;
        shouldIntercept = false;
    }

    private boolean gateIsOpen(int direction) {
        if (EdgeGesturePolicy.systemZoneBlocks(
                direction, startedInTopExclusion, startedInSystemGestureZone)) {
            // Topo para baixo é da gaveta de notificações; embaixo para cima é
            // do gesto do sistema. O app não disputa nenhum dos dois.
            return false;
        }
        if (direction == DIRECTION_UP && sideZoneOpensUp && startedInSideZone) {
            // A beirada é o caminho fixo para a busca; o centro continua rolando.
            return true;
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
        // Dentro de uma lista rolável: só na beirada da direção do dedo.
        return direction == DIRECTION_UP ? !canScrollDown : !canScrollUp;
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
        if (bottomGestureExclusionPx <= 0) {
            return false;
        }
        float height = getHeight() > 0
                ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        // A faixa é medida a partir da borda de baixo: a janela é edge-to-edge,
        // então a própria tela é a referência.
        return rawY > height - bottomGestureExclusionPx;
    }

    /** Velocidade de soltura no sentido do gesto, em px/s; zero se não houve. */
    private float releaseVelocity() {
        VelocityTracker tracker = velocityTracker;
        if (tracker == null || axis == Axis.NONE) {
            return 0f;
        }
        tracker.computeCurrentVelocity(1000, maxFlingVelocity);
        float raw = axis == Axis.HORIZONTAL
                ? tracker.getXVelocity()
                : tracker.getYVelocity();
        return GestureVelocity.alongDirection(raw, gestureDirection);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        super.onDetachedFromWindow();
    }

    private float sideMinTravel() {
        float width = getWidth() > 0 ? getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        return SideGesturePolicy.percursoMinimo(
                width, getResources().getDisplayMetrics().density);
    }

    /**
     * Distância mínima para o gesto valer. Fechar é gesto curto e comum, com o
     * dedo já indo embora; abrir a busca compete com o polegar rolando a lista.
     * Daí a assimetria: 48dp e 5% para descer, 96dp e 8% para subir.
     */
    private float verticalMinTravel(int direction) {
        float height = getHeight() > 0
                ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        float density = getResources().getDisplayMetrics().density;
        boolean up = direction == DIRECTION_UP;
        float fromHeight = height * (up ? 0.08f : 0.05f);
        float floorDp = up ? 96f : 48f;
        return Math.max(floorDp * density, fromHeight);
    }

    /** A posição crua mais recente, usada no MOVE que assume o gesto. */
    private float lastRawX;
    private float lastRawY;
}
