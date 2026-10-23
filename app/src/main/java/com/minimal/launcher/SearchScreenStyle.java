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

    /** Piso do resultado: nomes longos encolhem até aqui antes de cortar. */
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

        // A barra tem cores próprias: as pintadas pela árvore não valem aqui.
        search.setTextColor(foreground);
        search.setHintTextColor(subdued);
        search.setTypeface(FontCombo.getSearchFont(activity));
        result.setTypeface(FontCombo.getTitleFont(activity));
        emptyHint.setTypeface(FontCombo.getInterfaceFont(activity));
        more.setTypeface(FontCombo.getInterfaceFont(activity));

        // O resultado é medido com a fonte já aplicada: o autoSize depende da
        // métrica dela para achar o maior tamanho que cabe em duas linhas.
        int minResultPx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, RESULT_FLOOR_SP,
                activity.getResources().getDisplayMetrics()));
        int maxResultPx = Math.max(minResultPx, Math.round(
                activity.getResources().getDimension(R.dimen.search_result_size) * scale));
        result.setTextSize(TypedValue.COMPLEX_UNIT_PX, maxResultPx);
        result.setAutoSizeTextTypeUniformWithConfiguration(
                minResultPx, maxResultPx, 1, TypedValue.COMPLEX_UNIT_PX);

        // O contador é informação secundária: recua sem sumir.
        more.setTextColor(subdued);
    }
}
