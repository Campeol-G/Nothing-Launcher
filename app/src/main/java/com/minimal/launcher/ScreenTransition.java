package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * O pager de duas telas dentro da mesma janela: a raiz atual anda com o dedo e
 * o preview do destino entra pelo lado oposto, 1:1. Só no fim a activity real
 * é aberta, quando o preview já ocupa a tela inteira.
 *
 * No fim do gesto, a distância que falta é percorrida por uma mola. A
 * velocidade de soltura entra como condição inicial: um dedo rápido termina
 * rápido, sem um tempo fixo igual para todo mundo.
 *
 * Nunca mexe em alpha da raiz atual. Era o alpha(0) da tentativa anterior que
 * deixava a Home transparente depois de voltar dos recentes.
 */
public final class ScreenTransition {

    public static final int AXIS_HORIZONTAL = 0;
    public static final int AXIS_VERTICAL = 1;

    /**
     * Mola das aberturas: rigidez média e amortecimento quase crítico. Sem
     * velocidade de soltura, ainda leva a tela ao fim em poucos décimos; com
     * ela, o fim acompanha o dedo em vez de esperar um tempo fixo.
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
     * Identifica a transição atual. Um cancelamento pode disparar o listener
     * de fim da mola antiga; sem o número, ele abriria a tela que já voltou.
     */
    private int animationToken;

    public ScreenTransition(@NonNull View current, @NonNull ViewGroup previewHost) {
        this.current = current;
        this.previewHost = previewHost;
    }

    /**
     * Começa um gesto. O preview precisa já estar inflado e pode estar no host;
     * se não estiver, é adicionado aqui.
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

    /** Distância atual do dedo, em px, já sem sinal. */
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

    /** O dedo voltou: as duas telas voltam e o preview some. */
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

        // A volta não usa a velocidade de soltura: quem não chegou ao limiar
        // pediu para voltar, e a mola não pode continuar empurrando.
        currentAnimation = startSpring(current, 0f, 0f, 0f, token, () -> {
            hidePreviews();
            if (after != null) {
                after.run();
            }
        });
        previewAnimation = startSpring(preview, previewTarget, previewTargetY, 0f, token, null);
    }

    /**
     * O gesto completou: as duas telas terminam de andar e só então a activity
     * real é iniciada. O preview fica visível até a nova janela cobrir esta;
     * removê-lo antes abriria um quadro de fundo.
     */
    public void complete(@NonNull Runnable swap, @Nullable Runnable after) {
        complete(swap, after, 0f);
    }

    /**
     * @param releaseVelocity velocidade de soltura no sentido do gesto, em px/s.
     *                        Ela não dispensa o limiar de distância: só decide
     *                        quão rápido a mola percorre o que falta.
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
     * Limpa o que ficou de um gesto anterior. Chamado no onResume, quando a
     * activity pode voltar depois de a tela de destino ter coberto a janela.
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
        // Restos de animações antigas de propriedade (ViewPropertyAnimator).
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
