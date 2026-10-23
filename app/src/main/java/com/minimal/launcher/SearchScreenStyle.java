package com.minimal.launcher;

import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * A pintura da busca num lugar só: a activity e o preview precisam sair
 * idênticos, senão a troca no fim do gesto pisca com fonte ou cor diferente.
 */
final class SearchScreenStyle {

    private SearchScreenStyle() {
    }

    static void apply(@NonNull AppCompatActivity activity, @NonNull View root) {
        View searchBar = root.findViewById(R.id.search_bar_container);
        EditText search = root.findViewById(R.id.search);
        TextView result = root.findViewById(R.id.search_result);
        TextView more = root.findViewById(R.id.search_more);
        TextView emptyHint = root.findViewById(R.id.search_empty_hint);
        TextView footer = root.findViewById(R.id.search_footer);

        int foreground = ThemeHelper.getSearchForegroundColor(activity);
        int subdued = ThemeHelper.getSearchPlaceholderColor(activity);
        float scale = LauncherUtils.getFontScale(activity);

        searchBar.setBackground(ThemeHelper.createRoundedRectDrawable(activity,
                ThemeHelper.getSearchBackgroundColor(activity),
                ThemeHelper.getSearchBarBorderColor(activity)));

        search.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.search_size) * scale);
        result.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.search_result_size) * scale);
        emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.search_size) * scale);
        more.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.settings_summary_size) * scale);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.settings_summary_size) * scale);

        // A barra tem cores próprias: as pintadas pela árvore não valem aqui.
        search.setTextColor(foreground);
        search.setHintTextColor(subdued);
        search.setTypeface(FontCombo.getSearchFont(activity));
        result.setTypeface(FontCombo.getTitleFont(activity));
        emptyHint.setTypeface(FontCombo.getInterfaceFont(activity));
        more.setTypeface(FontCombo.getInterfaceFont(activity));
        footer.setTypeface(FontCombo.getInterfaceFont(activity));

        // O contador e o rodapé são informação secundária: recuam sem sumir.
        more.setTextColor(subdued);
        footer.setTextColor(subdued);
        footer.setAlpha(0.55f);
    }
}
