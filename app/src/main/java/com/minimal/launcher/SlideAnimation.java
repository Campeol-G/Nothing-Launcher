package com.minimal.launcher;

import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;

/**
 * Screen entry and exit slides, shared by both lookup screens: two numbers in
 * two places give one screen 220ms and the other 170ms without anyone noticing.
 * Rule for both: it enters from the opposite side of the finger.
 */
public final class SlideAnimation {

    private SlideAnimation() {
    }

    /**
     * Short enough not to become a wait: 200ms is what the eye follows without
     * feeling like it is waiting. Below that the screen blinks; above it, the
     * gesture feels slow.
     */
    public static final long ENTER_DURATION_MS = 200L;
    public static final long EXIT_DURATION_MS = 170L;

    /** Slides in from the bottom, like pulling a drawer open. */
    public static void enterFromBottom(@NonNull View view) {
        if (!AnimationGate.deveAnimar(view.getContext())) {
            view.setTranslationY(0f);
            view.setAlpha(1f);
            return;
        }
        float height = heightOf(view);
        view.setTranslationY(height);
        view.setAlpha(0f);
        view.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    /** Fades out downward and only then runs what came after. */
    public static void exitToBottom(@NonNull View view, @NonNull Runnable onFinished) {
        if (!AnimationGate.deveAnimar(view.getContext())) {
            onFinished.run();
            return;
        }
        view.animate()
                .translationY(heightOf(view))
                .alpha(0f)
                .setDuration(EXIT_DURATION_MS)
                .setInterpolator(new AccelerateInterpolator(1.6f))
                .withEndAction(onFinished)
                .start();
    }

    /**
     * Slides in from one side.
     *
     * @param side SIDE_LEFT or SIDE_RIGHT, where it enters from.
     */
    public static void enterFromSide(@NonNull View view, int side) {
        if (!AnimationGate.deveAnimar(view.getContext())) {
            view.setTranslationX(0f);
            view.setAlpha(1f);
            return;
        }
        float width = widthOf(view);
        view.setTranslationX(side == SIDE_LEFT ? -width : width);
        view.setAlpha(0f);
        view.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    /** Leaves in the direction the finger went. */
    public static void exitToSide(@NonNull View view, int fingerDirection,
                                   @NonNull Runnable onFinished) {
        if (!AnimationGate.deveAnimar(view.getContext())) {
            onFinished.run();
            return;
        }
        view.animate()
                .translationX(fingerDirection == EdgeGestureLayout.DIRECTION_RIGHT
                        ? widthOf(view) : -widthOf(view))
                .alpha(0f)
                .setDuration(EXIT_DURATION_MS)
                .setInterpolator(new AccelerateInterpolator(1.6f))
                .withEndAction(onFinished)
                .start();
    }

    public static final int SIDE_LEFT = 1;
    public static final int SIDE_RIGHT = 2;

    private static float heightOf(@NonNull View view) {
        return view.getHeight() > 0 ? view.getHeight()
                : view.getResources().getDisplayMetrics().heightPixels;
    }

    private static float widthOf(@NonNull View view) {
        return view.getWidth() > 0 ? view.getWidth()
                : view.getResources().getDisplayMetrics().widthPixels;
    }
}
