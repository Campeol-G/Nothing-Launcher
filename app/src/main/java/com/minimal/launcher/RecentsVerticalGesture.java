package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * O gesto vertical dos recentes: para cima abre a busca, para baixo fecha.
 *
 * No centro, a lista é dona do arrasto para cima quando ainda pode rolar. Nas
 * beiradas laterais, o mesmo arrasto abre a busca: é o caminho fixo de quem
 * quer trocar de tela sem disputar o polegar que está rolando.
 */
public final class RecentsVerticalGesture {

    private final AppCompatActivity activity;
    private final EdgeGestureLayout root;
    private final View previewView;
    private final ScreenTransition transition;
    @NonNull
    private final Runnable closeAction;

    public RecentsVerticalGesture(@NonNull AppCompatActivity activity,
                                  @NonNull EdgeGestureLayout root,
                                  @NonNull ViewGroup previewHost,
                                  @NonNull Runnable closeAction) {
        this.activity = activity;
        this.root = root;
        this.closeAction = closeAction;
        this.previewView = ScreenPreview.search(activity);
        previewHost.addView(previewView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        previewView.setVisibility(View.INVISIBLE);
        this.transition = new ScreenTransition(root, previewHost);
        root.setSideZoneOpensUp(true);
    }

    /** O filho de rolagem muda com o que está na tela: lista ou dica. */
    public void bind(@NonNull View scrollChild) {
        root.setVerticalGesture(true, true, scrollChild, new Listener());
    }

    /** Limpa o que ficou do gesto anterior; chamar no onResume. */
    public void reset() {
        root.setTranslationY(0f);
        transition.reset();
    }

    private final class Listener implements EdgeGestureLayout.OnGestureListener {
        @Override
        public void onGestureStart(int direction) {
            if (direction == EdgeGestureLayout.DIRECTION_UP) {
                transition.begin(ScreenTransition.AXIS_VERTICAL, direction, previewView);
            }
        }

        @Override
        public void onGestureProgress(float distance, int direction) {
            if (direction == EdgeGestureLayout.DIRECTION_UP) {
                transition.update(distance);
            }
        }

        @Override
        public void onGestureCancel(int direction) {
            if (direction == EdgeGestureLayout.DIRECTION_UP) {
                transition.cancel(null);
            }
        }

        @Override
        public void onGestureComplete(int direction, float velocity) {
            if (direction == EdgeGestureLayout.DIRECTION_UP) {
                transition.complete(() -> {
                    activity.startActivity(SearchActivity.intentAfterPreview(activity));
                    activity.overridePendingTransition(0, 0);
                }, null, velocity);
            } else {
                // Descer mantém a animação curta de fechamento que a tela já
                // tinha; só a abertura ganhou a mola.
                closeAction.run();
            }
        }
    }
}
