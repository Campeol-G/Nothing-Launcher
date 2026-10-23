package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * O pager de duas telas dentro da mesma janela: a raiz atual anda com o dedo e
 * o preview do destino entra pelo lado oposto, 1:1. Só no fim a activity real
 * é aberta, quando o preview já ocupa a tela inteira.
 *
 * Nunca mexe em alpha da raiz atual. Era o alpha(0) da tentativa anterior que
 * deixava a Home transparente depois de voltar dos recentes.
 */
public final class ScreenTransition {

    public static final int AXIS_HORIZONTAL = 0;
    public static final int AXIS_VERTICAL = 1;

    /**
     * Curto o suficiente para o olho acompanhar o fim do gesto sem parecer que
     * a tela travou. O arrasto em si não tem duração: é 1:1 com o dedo.
     */
    private static final long DURACAO_MS = 180L;

    private final View current;
    private final ViewGroup previewHost;

    private int axis = AXIS_HORIZONTAL;
    private int direction = EdgeGestureLayout.DIRECTION_RIGHT;
    @Nullable
    private View preview;
    private boolean active;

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
        current.animate()
                .translationX(0f)
                .translationY(0f)
                .setDuration(DURACAO_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    hidePreviews();
                    if (after != null) {
                        after.run();
                    }
                })
                .start();
        preview.animate()
                .translationX(axis == AXIS_HORIZONTAL
                        ? SlideTransitionMath.previewTranslation(direction, 0f, size) : 0f)
                .translationY(axis == AXIS_VERTICAL
                        ? SlideTransitionMath.previewTranslation(direction, 0f, size) : 0f)
                .setDuration(DURACAO_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    /**
     * O gesto completou: as duas telas terminam de andar e só então a activity
     * real é iniciada. O preview fica visível até a nova janela cobrir esta;
     * removê-lo antes abriria um quadro de fundo.
     */
    public void complete(@NonNull Runnable swap, @Nullable Runnable after) {
        if (!active || preview == null) {
            swap.run();
            if (after != null) {
                after.run();
            }
            return;
        }
        active = false;
        float size = sizeForAxis();
        current.animate()
                .translationX(axis == AXIS_HORIZONTAL
                        ? SlideTransitionMath.currentTranslation(direction, size) : 0f)
                .translationY(axis == AXIS_VERTICAL
                        ? SlideTransitionMath.currentTranslation(direction, size) : 0f)
                .setDuration(DURACAO_MS)
                .setInterpolator(new AccelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    swap.run();
                    if (after != null) {
                        after.run();
                    }
                })
                .start();
        preview.animate()
                .translationX(0f)
                .translationY(0f)
                .setDuration(DURACAO_MS)
                .setInterpolator(new AccelerateInterpolator(1.6f))
                .start();
    }

    /**
     * Limpa o que ficou de um gesto anterior. Chamado no onResume, quando a
     * activity pode voltar depois de a tela de destino ter coberto a janela.
     */
    public void reset() {
        current.animate().cancel();
        for (int index = 0; index < previewHost.getChildCount(); index++) {
            View child = previewHost.getChildAt(index);
            child.animate().cancel();
            child.setVisibility(View.INVISIBLE);
            child.setTranslationX(0f);
            child.setTranslationY(0f);
        }
        current.setTranslationX(0f);
        current.setTranslationY(0f);
        preview = null;
        active = false;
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
