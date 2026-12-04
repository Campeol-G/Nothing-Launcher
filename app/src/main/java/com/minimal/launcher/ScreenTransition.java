package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * The two-screen pager inside the same window: the current root moves with the
 * finger and the destination preview comes in from the opposite side, 1:1.
 * Only at the end is the real activity opened, once the preview already fills
 * the whole screen.
 *
 * At the end of the gesture, the remaining distance is covered by a spring. The
 * release velocity enters as the initial condition: a fast finger finishes
 * fast, instead of a fixed time that is the same for everyone.
 *
 * It never touches the alpha of the current root. It was the alpha(0) of the
 * previous attempt that left Home transparent after coming back from recents.
 */
public final class ScreenTransition {

    public static final int AXIS_HORIZONTAL = 0;
    public static final int AXIS_VERTICAL = 1;

    /**
     * Opening spring: medium stiffness and almost critical damping. Without a
     * release velocity it still takes the screen to the end in a few tenths;
     * with one, the end follows the finger instead of waiting a fixed time.
     */
    private static final float SPRING_STIFFNESS = 500f;
    private static final float SPRING_DAMPING = 0.9f;

    private final View current;
    private final ViewGroup previewHost;

    private int axis = AXIS_HORIZONTAL;
    private int direction = EdgeGestureLayout.DIRECTION_RIGHT;
    @Nullable
    private View preview;
    private boolean active;

    @Nullable
    private SpringAnimation currentAnimation;
    @Nullable
    private SpringAnimation previewAnimation;

    /**
     * Identifies the current transition. A cancellation can fire the old
     * spring's end listener; without the number, it would open a screen that has
     * already gone back.
     */
    private int animationToken;

    public ScreenTransition(@NonNull View current, @NonNull ViewGroup previewHost) {
        this.current = current;
        this.previewHost = previewHost;
    }

    /**
     * Starts a gesture. The preview must already be inflated and may already be
     * in the host; if it is not, it is added here.
     */
    public void begin(int axis, int direction, @NonNull View preview) {
        reset();
        this.axis = axis;
        this.direction = direction;
        this.preview = preview;

        if (preview.getParent() == null) {
            previewHost.addView(preview, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        for (int index = 0; index < previewHost.getChildCount(); index++) {
            View child = previewHost.getChildAt(index);
            child.setVisibility(child == preview ? View.VISIBLE : View.INVISIBLE);
        }
        preview.setTranslationX(0f);
        preview.setTranslationY(0f);
        update(0f);
        active = true;
    }

    /** Current finger distance, in px, already unsigned. */
    public void update(float distance) {
        if (preview == null) {
            return;
        }
        float size = sizeForAxis();
        float clamped = Math.max(0f, Math.min(size, distance));
        if (axis == AXIS_HORIZONTAL) {
            current.setTranslationX(SlideTransitionMath.currentTranslation(direction, clamped));
            current.setTranslationY(0f);
            preview.setTranslationX(SlideTransitionMath.previewTranslation(direction, clamped, size));
            preview.setTranslationY(0f);
        } else {
            current.setTranslationX(0f);
            current.setTranslationY(SlideTransitionMath.currentTranslation(direction, clamped));
            preview.setTranslationX(0f);
            preview.setTranslationY(SlideTransitionMath.previewTranslation(direction, clamped, size));
        }
    }

    /** The finger went back: both screens return and the preview disappears. */
    public void cancel(@Nullable Runnable after) {
        if (!active || preview == null) {
            hidePreviews();
            if (after != null) {
                after.run();
            }
            return;
        }
        active = false;
        float size = sizeForAxis();
        float previewTarget = axis == AXIS_HORIZONTAL
                ? SlideTransitionMath.previewTranslation(direction, 0f, size) : 0f;
        float previewTargetY = axis == AXIS_VERTICAL
                ? SlideTransitionMath.previewTranslation(direction, 0f, size) : 0f;
        int token = ++animationToken;

        // The way back does not use the release velocity: whoever did not reach
        // the threshold asked to go back, and the spring cannot keep pushing.
        currentAnimation = startSpring(current, 0f, 0f, 0f, token, () -> {
            hidePreviews();
            if (after != null) {
                after.run();
            }
        });
        previewAnimation = startSpring(preview, previewTarget, previewTargetY, 0f, token, null);
    }

    /**
     * The gesture completed: both screens finish moving and only then the real
     * activity starts. The preview stays visible until the new window covers
     * this one; removing it earlier would show a frame of the background.
     */
    public void complete(@NonNull Runnable swap, @Nullable Runnable after) {
        complete(swap, after, 0f);
    }

    /**
     * @param releaseVelocity release velocity along the gesture direction, in px/s.
     *                        It does not skip the distance threshold: it only
     *                        decides how fast the spring covers what is left.
     */
    public void complete(@NonNull Runnable swap, @Nullable Runnable after,
                         float releaseVelocity) {
        if (!active || preview == null) {
            swap.run();
            if (after != null) {
                after.run();
            }
            return;
        }
        active = false;
        float size = sizeForAxis();
        float velocity = SlideTransitionMath.signedVelocity(direction, releaseVelocity);
        float currentTarget = axis == AXIS_HORIZONTAL
                ? SlideTransitionMath.currentTranslation(direction, size) : 0f;
        float currentTargetY = axis == AXIS_VERTICAL
                ? SlideTransitionMath.currentTranslation(direction, size) : 0f;
        int token = ++animationToken;

        currentAnimation = startSpring(current, currentTarget, currentTargetY, velocity, token,
                () -> {
                    swap.run();
                    if (after != null) {
                        after.run();
                    }
                });
        previewAnimation = startSpring(preview, 0f, 0f, velocity, token, null);
    }

    /**
     * Clears whatever a previous gesture left behind. Called from onResume, when
     * the activity may come back after the destination screen covered the
     * window.
     */
    public void reset() {
        cancelAnimations();
        for (int index = 0; index < previewHost.getChildCount(); index++) {
            View child = previewHost.getChildAt(index);
            child.setVisibility(View.INVISIBLE);
            child.setTranslationX(0f);
            child.setTranslationY(0f);
        }
        current.setTranslationX(0f);
        current.setTranslationY(0f);
        preview = null;
        active = false;
    }

    @NonNull
    private SpringAnimation startSpring(@NonNull View view,
                                        float targetX,
                                        float targetY,
                                        float velocity,
                                        int token,
                                        @Nullable Runnable endAction) {
        boolean horizontal = axis == AXIS_HORIZONTAL;
        SpringAnimation animation = new SpringAnimation(view,
                horizontal ? DynamicAnimation.TRANSLATION_X : DynamicAnimation.TRANSLATION_Y);
        animation.setSpring(new SpringForce(horizontal ? targetX : targetY)
                .setStiffness(SPRING_STIFFNESS)
                .setDampingRatio(SPRING_DAMPING));
        animation.setStartVelocity(velocity);
        if (endAction != null) {
            animation.addEndListener((ended, canceled, value, endVelocity) -> {
                if (!canceled && token == animationToken) {
                    endAction.run();
                }
            });
        }
        animation.start();
        return animation;
    }

    private void cancelAnimations() {
        animationToken++;
        if (currentAnimation != null) {
            currentAnimation.cancel();
            currentAnimation = null;
        }
        if (previewAnimation != null) {
            previewAnimation.cancel();
            previewAnimation = null;
        }
        // Leftovers from older property animations (ViewPropertyAnimator).
        current.animate().cancel();
        for (int index = 0; index < previewHost.getChildCount(); index++) {
            previewHost.getChildAt(index).animate().cancel();
        }
    }

    private void hidePreviews() {
        for (int index = 0; index < previewHost.getChildCount(); index++) {
            previewHost.getChildAt(index).setVisibility(View.INVISIBLE);
        }
    }

    private float sizeForAxis() {
        if (axis == AXIS_HORIZONTAL) {
            return current.getWidth() > 0 ? current.getWidth()
                    : current.getResources().getDisplayMetrics().widthPixels;
        }
        return current.getHeight() > 0 ? current.getHeight()
                : current.getResources().getDisplayMetrics().heightPixels;
    }
}
