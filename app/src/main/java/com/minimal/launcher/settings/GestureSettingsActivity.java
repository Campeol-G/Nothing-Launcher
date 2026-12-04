package com.minimal.launcher.settings;

import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.GestureSettings;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;

/**
 * Settings → Gestures. The two actions are children of a real parent row, not
 * loose headers: each one opens a picker with the possible directions.
 */
public final class GestureSettingsActivity extends AppCompatActivity {

    private Prefs prefs;
    private SettingsUi ui;
    private RecentsGesture recentsGesture;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gesture_settings);

        prefs = new Prefs(this);
        ui = new SettingsUi(this);

        EdgeGestureLayout root = findViewById(R.id.root);
        ViewGroup previewHost = findViewById(R.id.preview_host);
        TextView title = findViewById(R.id.gesture_title);
        TextView hint = findViewById(R.id.gesture_hint);
        LinearLayout rows = findViewById(R.id.gesture_rows);

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        title.setTypeface(FontCombo.getTitleFont(this));
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_title_size));
        hint.setTypeface(FontCombo.getInterfaceFont(this));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_summary_size));

        buildRows(rows);

        // After every findViewById: the preview inflates a tree with repeated ids
        // and must not steal this screen's root.
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Coming back from recents leaves the root offset; the direction may also
        // have changed through an imported backup while this screen was stopped.
        recentsGesture.bind();
        recentsGesture.reset();
    }

    private void buildRows(@NonNull LinearLayout rows) {
        View recentsRow = ui.option(getString(R.string.gesture_recents_title),
                recentsLabel(prefs.getGestureRecents()),
                () -> ui.chooseSingle(
                        getString(R.string.gesture_recents_title),
                        new String[]{getString(R.string.gesture_left),
                                getString(R.string.gesture_right),
                                getString(R.string.gesture_both_horizontal)},
                        recentsIndex(prefs.getGestureRecents()),
                        index -> {
                            prefs.setGestureRecents(index == 0
                                    ? GestureSettings.Horizontal.LEFT
                                    : index == 1
                                            ? GestureSettings.Horizontal.RIGHT
                                            : GestureSettings.Horizontal.BOTH);
                            recreate();
                        }));
        // G2: larger touch target on the Settings → recents path (+8dp vertical).
        int extra = Math.round(8f * getResources().getDisplayMetrics().density);
        recentsRow.setPadding(recentsRow.getPaddingLeft(),
                recentsRow.getPaddingTop() + extra,
                recentsRow.getPaddingRight(),
                recentsRow.getPaddingBottom() + extra);
        rows.addView(recentsRow);

        rows.addView(ui.option(getString(R.string.gesture_search_title),
                searchLabel(prefs.getGestureSearch()),
                () -> ui.chooseSingle(
                        getString(R.string.gesture_search_title),
                        new String[]{getString(R.string.gesture_up),
                                getString(R.string.gesture_down),
                                getString(R.string.gesture_both_vertical)},
                        searchIndex(prefs.getGestureSearch()),
                        index -> {
                            prefs.setGestureSearch(index == 0
                                    ? GestureSettings.Vertical.UP
                                    : index == 1
                                            ? GestureSettings.Vertical.DOWN
                                            : GestureSettings.Vertical.BOTH);
                            recreate();
                        })));
    }

    private String recentsLabel(@NonNull GestureSettings.Horizontal value) {
        switch (value) {
            case LEFT:
                return getString(R.string.gesture_left);
            case RIGHT:
                return getString(R.string.gesture_right);
            default:
                return getString(R.string.gesture_both_horizontal);
        }
    }

    private int recentsIndex(@NonNull GestureSettings.Horizontal value) {
        switch (value) {
            case LEFT:
                return 0;
            case RIGHT:
                return 1;
            default:
                return 2;
        }
    }

    private String searchLabel(@NonNull GestureSettings.Vertical value) {
        switch (value) {
            case UP:
                return getString(R.string.gesture_up);
            case DOWN:
                return getString(R.string.gesture_down);
            default:
                return getString(R.string.gesture_both_vertical);
        }
    }

    private int searchIndex(@NonNull GestureSettings.Vertical value) {
        switch (value) {
            case UP:
                return 0;
            case DOWN:
                return 1;
            default:
                return 2;
        }
    }
}
