package com.minimal.launcher;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.recents.RecentAppsSource;
import com.minimal.launcher.recents.RecentListAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * A tela de destino em uma View, para entrar junto com o arrasto. Usa o mesmo
 * layout e o mesmo tema da activity real; a diferença é que não recebe toque,
 * não abre teclado e a raiz fica com id NO_ID para não roubar o findViewById
 * da tela de verdade.
 */
public final class ScreenPreview {

    private ScreenPreview() {
    }

    /** Preview da busca parada, sem teclado e sem consulta. */
    @NonNull
    public static View search(@NonNull AppCompatActivity activity) {
        View root = LayoutInflater.from(activity)
                .inflate(R.layout.activity_search, null, false);
        root.setId(View.NO_ID);
        // O overload de Context pinta só a view; o de Activity trocaria o
        // windowBackground da tela atual pela cor da busca.
        ThemeHelper.paint((Context) activity, root, true);
        ThemeHelper.applyInsets(activity, root, 26, 22, 10);
        SearchScreenStyle.apply(activity, root);

        EditText search = root.findViewById(R.id.search);
        search.setFocusable(false);
        search.setFocusableInTouchMode(false);
        search.setInputType(InputType.TYPE_NULL);
        search.setCursorVisible(false);

        root.findViewById(R.id.search_result_block).setVisibility(View.GONE);
        TextView hint = root.findViewById(R.id.search_empty_hint);
        hint.setText(R.string.search_idle_hint);
        hint.setVisibility(View.VISIBLE);

        makePreview(root);
        return root;
    }

    /** Preview dos recentes com a última lista conhecida. */
    @NonNull
    public static RecentsPreview recents(@NonNull AppCompatActivity activity) {
        View root = LayoutInflater.from(activity)
                .inflate(R.layout.activity_recent_apps, null, false);
        root.setId(View.NO_ID);
        ThemeHelper.paint((Context) activity, root, false);
        ThemeHelper.applyInsets(activity, root, 26, 30, 18);

        View hintScroll = root.findViewById(R.id.recent_hint_scroll);
        TextView hint = root.findViewById(R.id.recent_hint);
        TextView clearAll = root.findViewById(R.id.recent_clear_all);
        styleRecentsFooter(activity, hint, clearAll);

        RecyclerView list = root.findViewById(R.id.recent_apps_list);
        LinearLayoutManager lines = new LinearLayoutManager(activity);
        lines.setStackFromEnd(true);
        list.setLayoutManager(lines);
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);

        RecentListAdapter adapter = new RecentListAdapter(activity, new ArrayList<>(), null);
        list.setAdapter(adapter);

        RecentsPreview preview = new RecentsPreview(root, adapter, hintScroll, hint, clearAll);
        preview.refresh();
        makePreview(root);
        return preview;
    }

    private static void styleRecentsFooter(@NonNull AppCompatActivity activity,
                                           @NonNull TextView hint,
                                           @NonNull TextView clearAll) {
        int foreground = ThemeHelper.getHomeForegroundColor(activity);
        float scale = LauncherUtils.getFontScale(activity);
        for (TextView footer : new TextView[]{clearAll, hint}) {
            footer.setTypeface(FontCombo.getInterfaceFont(activity));
            footer.setTextColor(foreground);
        }
        clearAll.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.recent_clear_all_size) * scale);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(R.dimen.recent_hint_size) * scale);
    }

    private static void makePreview(@NonNull View root) {
        root.setVisibility(View.INVISIBLE);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.setFocusable(false);
        root.setFocusableInTouchMode(false);
        root.setClickable(false);
    }

    /** O preview dos recentes guarda o adapter para atualizar a lista a cada gesto. */
    public static final class RecentsPreview {

        private final View root;
        private final RecentListAdapter adapter;
        private final View hintScroll;
        private final TextView hint;
        private final TextView clearAll;

        RecentsPreview(@NonNull View root,
                       @NonNull RecentListAdapter adapter,
                       @NonNull View hintScroll,
                       @NonNull TextView hint,
                       @NonNull TextView clearAll) {
            this.root = root;
            this.adapter = adapter;
            this.hintScroll = hintScroll;
            this.hint = hint;
            this.clearAll = clearAll;
        }

        @NonNull
        public View root() {
            return root;
        }

        /** Relê o cache: a lista pode ter mudado desde a última vez que a Home apareceu. */
        public void refresh() {
            List<AppEntry> entries = RecentAppsSource.cachedEntries();
            adapter.setItems(entries);
            if (entries.isEmpty()) {
                boolean missing = RecentAppsSource.cachedShizukuMissing();
                clearAll.setVisibility(View.GONE);
                hintScroll.setVisibility(View.VISIBLE);
                hint.setVisibility(View.VISIBLE);
                // O aviso do Shizuku é acionável na tela real, e lá não fica
                // apagado; a dica de lista vazia é secundária.
                hint.setAlpha(missing ? 1f : 0.7f);
                hint.setText(missing
                        ? R.string.recent_shizuku_required
                        : R.string.recent_empty);
            } else {
                clearAll.setVisibility(View.VISIBLE);
                hintScroll.setVisibility(View.GONE);
                hint.setVisibility(View.GONE);
            }
        }
    }
}
