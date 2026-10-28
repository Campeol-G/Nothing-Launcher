package com.minimal.launcher.settings;

import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.ThemeHelper;

import java.util.function.Consumer;

/**
 * The rows and the single-choice dialog of both settings screens. They are
 * deliberately identical: the child screen must not look like it belongs to
 * another app.
 */
public final class SettingsUi {

    public interface OnPicked {
        void onPicked(int index);
    }

    private final AppCompatActivity activity;

    public SettingsUi(@NonNull AppCompatActivity activity) {
        this.activity = activity;
    }

    /** Row with title and current value; the tap opens the picker or another screen. */
    @NonNull
    public View option(String title, String valueLabel, @NonNull Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.START);
        row.setBackground(ripple());
        row.setClickable(true);
        row.setFocusable(true);

        row.addView(label(title, R.dimen.settings_row_size, false));
        TextView value = label(valueLabel, R.dimen.settings_summary_size, true);
        row.addView(value, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    /** On/off row: the question here is one of state, not of choice. */
    @NonNull
    public View toggle(String title, String summary, boolean enabled,
                       @NonNull Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(ripple());
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(label(title, R.dimen.settings_row_size, false));
        texts.addView(label(summary, R.dimen.settings_summary_size, true));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch switchView = new Switch(activity);
        switchView.setChecked(enabled);
        switchView.setTextColor(ThemeHelper.getHomeForegroundColor(activity));
        // The Switch is only the picture: the target is the whole row. Clickable,
        // it would consume the touch and toggle itself, and the preference would
        // never be saved.
        switchView.setClickable(false);
        switchView.setFocusable(false);
        row.setOnClickListener(v -> {
            switchView.setChecked(!switchView.isChecked());
            onChange.accept(switchView.isChecked());
        });
        row.addView(switchView);

        return row;
    }

    @NonNull
    public TextView label(String text, int sizeRes, boolean secondary) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(sizeRes));
        // They are born after ThemeHelper.paint(), which only reaches the tree
        // that already existed: without this color they would vanish over a dark
        // combo.
        view.setTextColor(ThemeHelper.getHomeForegroundColor(activity));
        view.setTypeface(FontCombo.getInterfaceFont(activity));
        if (secondary) {
            // Recessed, but still readable: the current value is information, not decoration.
            view.setAlpha(0.7f);
        }
        return view;
    }

    /** selectableItemBackground is resolved by the theme; it does not exist as a resource. */
    @Nullable
    Drawable ripple() {
        TypedValue value = new TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId != 0
                ? ContextCompat.getDrawable(activity, value.resourceId)
                : null;
    }

    public void chooseSingle(String title, String[] labels, int selectedIndex,
                             @NonNull OnPicked onPicked) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setSingleChoiceItems(labels, selectedIndex, (dialog, which) -> {
                    onPicked.onPicked(which);
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
