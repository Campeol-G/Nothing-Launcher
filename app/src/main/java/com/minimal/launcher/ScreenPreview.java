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
 * The destination screen as a View, so it can come in along with the drag. It
 * uses the same layout and the same theme as the real activity; the difference
 * is that it takes no touch, opens no keyboard, and its root gets id NO_ID so
 * it does not steal the real screen's findViewById.
 */
public final class ScreenPreview {

    private ScreenPreview() {
    }

    /** Preview of the idle search screen, without keyboard and without a query. */
    @NonNull
    public static View search(@NonNull AppCompatActivity activity) {
        View root = LayoutInflater.from(activity)
                .inflate(R.layout.activity_search, null, false);
        root.setId(View.NO_ID);
        // The Context overload paints the view only; the Activity one would swap
        // the current screen's windowBackground for the search color.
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

    /** Recents preview with the last known list. */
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

    /** The recents preview keeps the adapter so it can refresh the list on every gesture. */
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

        /** Re-reads the cache: the list may have changed since Home last appeared. */
        public void refresh() {
            List<AppEntry> entries = RecentAppsSource.cachedEntries();
            adapter.setItems(entries);
            if (entries.isEmpty()) {
                boolean missing = RecentAppsSource.cachedShizukuMissing();
                clearAll.setVisibility(View.GONE);
                hintScroll.setVisibility(View.VISIBLE);
                hint.setVisibility(View.VISIBLE);
                // The Shizuku notice is actionable on the real screen, and there
                // it is not dimmed; the empty-list tip is secondary.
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
