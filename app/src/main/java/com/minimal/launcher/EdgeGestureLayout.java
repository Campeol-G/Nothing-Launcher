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
 * Resolves the conflict between scrolling a list and opening another screen with
 * the same gesture: the list fits → the gesture works anywhere; it scrolls →
 * inside it only scrolling, and at the edge it takes over. The gate is
 * reevaluated on every MOVE.
 *
 * The displacement is the current one, not the largest traveled so far: moving
 * the finger back must move the screen back. Crossing the origin cancels and
 * locks the axis until release, so the gesture does not rearm itself in the
 * middle of the touch.
 */
public class EdgeGestureLayout extends FrameLayout {

    public static final int DIRECTION_UP = 1;
    public static final int DIRECTION_DOWN = -1;
    public static final int DIRECTION_LEFT = 2;
    public static final int DIRECTION_RIGHT = -2;

    /** What the screen does with the drag. Distance in px, already unsigned. */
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
         * The gesture completed and the screen is going to open. The velocity is
         * the release velocity along the gesture direction, in px/s; whoever does
         * not use the spring can ignore it.
         */
        default void onGestureComplete(int direction, float velocity) {
            onGestureComplete(direction);
        }

        /** For whoever only wants to act at the end, without following the finger. */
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
     * The app that owns the side drag when the touch starts on top of it.
     * The rule is SideGesturePolicy.screenGestureApplies(boolean).
     */
    public interface SideGestureBlocker {
        /**
         * @param rawX absolute touch coordinate, as it comes in the MotionEvent.
         * @param rawY same.
         * @return true when there is an app under the finger, and the drag belongs to it.
         */
        boolean hasAppAt(float rawX, float rawY);
    }

    private enum Axis {NONE, HORIZONTAL, VERTICAL}

    // Vertical configuration.
    private boolean verticalEnabled;
    private boolean allowUp;
    private boolean allowDown;
    @Nullable
    private View scrollChild;
    @Nullable
    private OnGestureListener verticalListener;

    // Horizontal configuration.
    private boolean sideEnabled;
    private boolean allowLeft;
    private boolean allowRight;
    @Nullable
    private OnGestureListener sideListener;
    @Nullable
    private SideGestureBlocker sideBlocker;

    /** Did the touch start on top of a row? Decided on DOWN and valid until release. */
    private boolean sideBlocked;

    /**
     * The touch's axis. Once chosen, the other one does not take over until UP:
     * without this a canceled horizontal drag became vertical on the same touch.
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
     * Band at the bottom edge where the upward gesture belongs to the system. For
     * going down there is no dispute: the band only blocks the upward direction.
     */
    private int bottomGestureExclusionPx;

    /**
     * Only recents turn this on: pulling up from the edges opens search even with
     * a scrollable list. In the center, the list still owns the drag.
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
     * Turns on the vertical gesture. Both directions may be allowed at the same
     * time; whichever the finger takes first owns the touch.
     *
     * @param scrollChild the list that disputes the gesture, or null if there is none.
     * @param listener    what to do during and at the end of the gesture; null turns it off.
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
     * Compatibility with the screens that only close in one direction. Search
     * still uses this to go down.
     */
    public void setEdgeGesture(int direction,
                               @Nullable View scrollChild,
                               @NonNull OnGestureListener listener) {
        setVerticalGesture(direction == DIRECTION_UP, direction == DIRECTION_DOWN,
                scrollChild, listener);
    }

    /**
     * Turns on the horizontal drag. The directions are independent: the settings
     * preference picks left, right or both.
     */
    public void setSideGesture(boolean allowLeft, boolean allowRight,
                               @Nullable OnGestureListener listener) {
        this.allowLeft = allowLeft;
        this.allowRight = allowRight;
        this.sideEnabled = listener != null && (allowLeft || allowRight);
        this.sideListener = listener;
    }

    /** Only recents turn this on; on the others it is null, and the gesture works everywhere. */
    public void setSideGestureBlocker(@Nullable SideGestureBlocker blocker) {
        this.sideBlocker = blocker;
    }

    /** Height of the bottom band where the upward gesture does not count, in px. */
    public void setBottomGestureExclusion(int pixels) {
        bottomGestureExclusionPx = Math.max(0, pixels);
    }

    /**
     * Turns on the side band for the upward gesture. Only recents use it: in the
     * center the list scrolls; at the edges the upward drag opens search even with
     * a scrollable list. The band is the one from
     * {@link EdgeGesturePolicy#sideZonePx(int, float)}.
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

    /** Clears a touch's state without firing callbacks. Used in onResume. */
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
        // After taking over, the event is ours until UP, even if the gesture was
        // canceled: returning false midway would hand the rest to the list.
        if (ownsTouch || shouldIntercept) {
            return true;
        }
        boolean handled = super.onTouchEvent(event);
        // Without this the downward gesture never starts: the DOWN goes out
        // unhandled and the system stops delivering events. For up, the list
        // holds them.
        if (handled || event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        return false;
    }

    /** State machine: returns whether this event should take over the touch. */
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
                // The UP still needs to be consumed by whoever already owned it.
                return owned;
            }

            case MotionEvent.ACTION_POINTER_DOWN:
                // Second finger: cancel, so there is no pinch to handle. The axis
                // stays locked until UP so the gesture does not restart.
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
        sideBlocked = sideBlocker != null && sideBlocker.hasAppAt(downX, downY);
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
                // The row owns the gesture; the axis locks so the vertical one
                // cannot steal the same drag midway.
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
        // A diagonal does not say which way to go. The horizontal one already tried before.
        if (Math.abs(dy) < Math.abs(dx) * SideGesturePolicy.AXIS_LOCK) {
            return false;
        }
        if (Math.abs(dy) <= touchSlop) {
            return false;
        }

        int direction = dy < 0f ? DIRECTION_UP : DIRECTION_DOWN;
        if (!(direction == DIRECTION_UP ? allowUp : allowDown)) {
            // Direction turned off: lock the axis and let the list scroll. Without
            // this the finger could reverse and open the screen the person
            // disabled.
            axis = Axis.VERTICAL;
            cancelLongPress();
            return false;
        }
        if (!gateIsOpen(direction)) {
            // The list is scrolling. No lock: on a later MOVE it reaches the edge
            // and the gesture takes over from there, without skipping the screen.
            verticalGateWasClosed = true;
            return false;
        }

        // The touch may have started on the root (empty area): its long press must
        // not fire in the middle of the gesture.
        cancelLongPress();
        beginGesture(Axis.VERTICAL, direction, dx, dy, verticalGateWasClosed,
                verticalMinTravel(direction));
        return true;
    }

    /**
     * @param anchorAtCurrent true when the gesture started after the list had
     *                        already scrolled: the screen cannot skip the travel
     *                        already spent.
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
     * @param event null on the MOVE that took over the gesture: the downX/anchor
     *              fields already say where the finger is.
     */
    private void updateHorizontal(@Nullable MotionEvent event) {
        float rawX = event != null ? event.getRawX() : lastRawX;
        float dx = rawX - anchorX;
        if (SideGesturePolicy.crossedOrigin(dx, gestureDirection == DIRECTION_RIGHT)) {
            cancelCurrent();
            return;
        }
        gestureDistance = Math.abs(dx);
        notifyProgress();
    }

    private void updateVertical(@Nullable MotionEvent event) {
        float rawY = event != null ? event.getRawY() : lastRawY;
        float dy = rawY - anchorY;
        // Up is negative; down is positive.
        boolean positiveDirection = gestureDirection == DIRECTION_DOWN;
        if (SideGesturePolicy.crossedOrigin(dy, positiveDirection)) {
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
            // Top downward belongs to the notification shade; bottom upward
            // belongs to the system gesture. The app disputes neither.
            return false;
        }
        if (direction == DIRECTION_UP && sideZoneOpensUp && startedInSideZone) {
            // The edge is the fixed path to search; the center keeps scrolling.
            return true;
        }
        if (scrollChild == null) {
            return true;
        }
        boolean canScrollUp = scrollChild.canScrollVertically(-1);
        boolean canScrollDown = scrollChild.canScrollVertically(1);

        if (!canScrollUp && !canScrollDown) {
            // It fits entirely: the gesture works anywhere on the screen.
            return true;
        }
        if (!inChildAtDown) {
            return true;
        }
        // Inside a scrollable list: only at the edge in the finger's direction.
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

    /** Did the touch start in the bottom band that belongs to the system? */
    private boolean startsInBottomGestureExclusion(float rawY) {
        if (bottomGestureExclusionPx <= 0) {
            return false;
        }
        float height = getHeight() > 0
                ? getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        // The band is measured from the bottom edge: the window is edge-to-edge,
        // so the screen itself is the reference.
        return rawY > height - bottomGestureExclusionPx;
    }

    /** Release velocity along the gesture direction, in px/s; zero if there was none. */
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
        return SideGesturePolicy.minTravelPx(
                width, getResources().getDisplayMetrics().density);
    }

    /**
     * Minimum distance for the gesture to count. Closing is a short, common
     * gesture, with the finger already on its way out; opening search competes
     * with the thumb scrolling the list. Hence the asymmetry: 48dp and 5% to go
     * down, 96dp and 8% to go up.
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

    /** The most recent raw position, used on the MOVE that takes over the gesture. */
    private float lastRawX;
    private float lastRawY;
}
