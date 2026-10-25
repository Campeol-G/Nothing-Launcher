package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.recents.RecentAppsActivity;

/**
 * O gesto lateral que abre os recentes, igual em todas as telas que o têm.
 * Concentrar aqui evita a divergência que existia antes: uma tela lia a
 * preferência, outra ignorava, e a máscara de direções liberava as duas.
 */
public final class RecentsGesture {

    private final AppCompatActivity activity;
    private final EdgeGestureLayout root;
    @Nullable
    private final ScreenPreview.RecentsPreview preview;
    @Nullable
    private final View previewView;
    @Nullable
    private final ScreenTransition transition;

    public RecentsGesture(@NonNull AppCompatActivity activity,
                          @NonNull EdgeGestureLayout root,
                          @Nullable ViewGroup previewHost) {
        this.activity = activity;
        this.root = root;
        if (previewHost != null) {
            this.preview = ScreenPreview.recents(activity);
            this.previewView = preview.root();
            previewHost.addView(previewView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            previewView.setVisibility(View.INVISIBLE);
            this.transition = new ScreenTransition(root, previewHost);
        } else {
            this.preview = null;
            this.previewView = null;
            this.transition = null;
        }
    }

    /** Relê a preferência. Chamar no onCreate e de novo no onResume. */
    public void bind() {
        GestureSettings.Horizontal directions = new Prefs(activity).getGestureRecents();
        root.setSideGesture(directions.allowsLeft(), directions.allowsRight(), new Listener());
    }

    /** Limpa o que ficou do gesto anterior; chamar no onResume. */
    public void reset() {
        root.setTranslationX(0f);
        if (transition != null) {
            transition.reset();
        }
    }

    private final class Listener implements EdgeGestureLayout.OnGestureListener {
        @Override
        public void onGestureStart(int direction) {
            if (transition == null || preview == null || previewView == null) {
                return;
            }
            preview.refresh();
            transition.begin(ScreenTransition.AXIS_HORIZONTAL, direction, previewView);
        }

        @Override
        public void onGestureProgress(float distance, int direction) {
            if (transition != null) {
                transition.update(distance);
            }
        }

        @Override
        public void onGestureCancel(int direction) {
            if (transition != null) {
                transition.cancel(null);
            }
        }

        @Override
        public void onGestureComplete(int direction, float velocity) {
            Runnable swap = () -> {
                activity.startActivity(RecentAppsActivity.intentAfterPreview(activity, direction));
                activity.overridePendingTransition(0, 0);
            };
            if (transition != null) {
                transition.complete(swap, null, velocity);
            } else {
                swap.run();
            }
        }
    }
}
