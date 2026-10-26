package com.minimal.launcher;

import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * The search screen's painting in a single place: the activity and the preview
 * must come out identical, otherwise the swap at the end of the gesture blinks
 * with a different font or color.
 */
final class SearchScreenStyle {

    /** Result floor: long names shrink down to here before being cut. */
    private static final int RESULT_FLOOR_SP = 18;

    private SearchScreenStyle() {
    }

    static void apply(@NonNull AppCompatActivity activity, @NonNull View root) {
        View searchBar = root.findViewById(R.id.search_bar_container);
        EditText search = root.findViewById(R.id.search);
        TextView result = root.findViewById(R.id.search_result);
        TextView more = root.findViewById(R.id.search_more);
        TextView emptyHint = root.findViewById(R.id.search_empty_hint);

        int foreground = ThemeHelper.getSearchForegroundColor(activity);
        int subdued = ThemeHelper.getSearchPlaceholderColor(activity);
        float scale = LauncherUtils.getFontScale(activity);

        searchBar.setBackground(ThemeHelper.createRoundedRectDrawable(activity,
                ThemeHelper.getSearchBackgroundColor(activity),
                ThemeHelper.getSearchBarBorderColor(activity)));

        search.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.search_size) * scale);
        emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.search_size) * scale);
        more.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.settings_summary_size) * scale);

        // The bar has colors of its own: the ones painted by the tree do not apply here.
        search.setTextColor(foreground);
        search.setHintTextColor(subdued);
        search.setTypeface(FontCombo.getSearchFont(activity));
        result.setTypeface(FontCombo.getTitleFont(activity));
        emptyHint.setTypeface(FontCombo.getInterfaceFont(activity));
        more.setTypeface(FontCombo.getInterfaceFont(activity));

        // The result is measured with the font already applied: autoSize depends
        // on its metrics to find the largest size that fits two lines.
        int minResultPx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, RESULT_FLOOR_SP,
                activity.getResources().getDisplayMetrics()));
        int maxResultPx = Math.max(minResultPx, Math.round(
                activity.getResources().getDimension(R.dimen.search_result_size) * scale));
        result.setTextSize(TypedValue.COMPLEX_UNIT_PX, maxResultPx);
        result.setAutoSizeTextTypeUniformWithConfiguration(
                minResultPx, maxResultPx, 1, TypedValue.COMPLEX_UNIT_PX);

        // The counter is secondary information: it recedes without disappearing.
        more.setTextColor(subdued);
    }
}
