package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Recents' vertical gesture: up opens search, down closes.
 *
 * In the center, the list owns the upward drag while it can still scroll. At the
 * side edges, the same drag opens search: it is the fixed path for whoever wants
 * to switch screens without disputing the thumb that is scrolling.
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

    /** The scroll child changes with whatever is on screen: list or hint. */
    public void bind(@NonNull View scrollChild) {
        root.setVerticalGesture(true, true, scrollChild, new Listener());
    }

    /** Clears whatever the previous gesture left behind; call in onResume. */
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
                // Going down keeps the short closing animation the screen
                // already had; only opening gained the spring.
                closeAction.run();
            }
        }
    }
}
