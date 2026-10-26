package com.minimal.launcher;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Home's vertical gesture that opens search. The search screen comes in as a
 * preview while the finger moves up (or down, if the preference allows it) and
 * the real activity is only opened once the preview is in place.
 */
public final class SearchGesture {

    private final AppCompatActivity activity;
    private final EdgeGestureLayout root;
    private final View scrollChild;
    private final View previewView;
    private final ScreenTransition transition;

    public SearchGesture(@NonNull AppCompatActivity activity,
                         @NonNull EdgeGestureLayout root,
                         @NonNull View scrollChild,
                         @NonNull ViewGroup previewHost) {
        this.activity = activity;
        this.root = root;
        this.scrollChild = scrollChild;
        this.previewView = ScreenPreview.search(activity);
        previewHost.addView(previewView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        previewView.setVisibility(View.INVISIBLE);
        this.transition = new ScreenTransition(root, previewHost);
    }

    /** Re-reads the preference. Call in onCreate and again in onResume. */
    public void bind() {
        GestureSettings.Vertical directions = new Prefs(activity).getGestureSearch();
        root.setVerticalGesture(directions.allowsUp(), directions.allowsDown(),
                scrollChild, new Listener());
    }

    /** Clears whatever the previous gesture left behind; call in onResume. */
    public void reset() {
        root.setTranslationY(0f);
        transition.reset();
    }

    private final class Listener implements EdgeGestureLayout.OnGestureListener {
        @Override
        public void onGestureStart(int direction) {
            transition.begin(ScreenTransition.AXIS_VERTICAL, direction, previewView);
        }

        @Override
        public void onGestureProgress(float distance, int direction) {
            transition.update(distance);
        }

        @Override
        public void onGestureCancel(int direction) {
            transition.cancel(null);
        }

        @Override
        public void onGestureComplete(int direction, float velocity) {
            transition.complete(() -> {
                activity.startActivity(SearchActivity.intentAfterPreview(activity));
                activity.overridePendingTransition(0, 0);
            }, null, velocity);
        }
    }
}
