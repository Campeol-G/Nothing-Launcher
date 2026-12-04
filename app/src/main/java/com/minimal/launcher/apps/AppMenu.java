package com.minimal.launcher.apps;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.minimal.launcher.R;

import java.util.ArrayList;
import java.util.List;

/** Long-press menu, the same on the home screen and in search: at most four text
 *  rows, no icon. The favorites limit comes from the caller, because each screen
 *  knows its own space. */
public final class AppMenu {

    /** What the screen does after a menu choice. */
    public interface Listener {
        /** Favorites changed: the source list needs to reload. */
        void onFavoritesChanged();

        /** The screen may simply close, if it wants to. */
        void onMenuDismissed();
    }

    private static final int ACTION_FAVORITE = 0;
    private static final int ACTION_INFO = 1;
    private static final int ACTION_UNINSTALL = 2;

    private AppMenu() {
    }

    public static void show(@NonNull final Context context,
                            @NonNull final AppEntry entry,
                            @Nullable final Listener listener) {
        show(context, entry, listener, Integer.MAX_VALUE);
    }

    /** The favorites limit comes from the caller: once it is reached, the app warns
     *  instead of adding. */
    public static void show(@NonNull final Context context,
                            @NonNull final AppEntry entry,
                            @Nullable final Listener listener,
                            final int maxFavorites) {
        final FavoritesStore favorites = new FavoritesStore(context);
        final boolean isFavorite = favorites.isFavorite(entry.component);
        final boolean canUninstall = AppRepository.get(context).canUninstall(entry.packageName);

        List<String> labels = new ArrayList<>(3);
        final List<Integer> actions = new ArrayList<>(3);

        labels.add(context.getString(isFavorite
                ? R.string.menu_remove_favorite
                : R.string.menu_add_favorite));
        actions.add(ACTION_FAVORITE);

        labels.add(context.getString(R.string.menu_app_info));
        actions.add(ACTION_INFO);

        if (canUninstall) {
            labels.add(context.getString(R.string.menu_uninstall));
            actions.add(ACTION_UNINSTALL);
        }

        if (actions.isEmpty()) {
            return;
        }

        new AlertDialog.Builder(context)
                .setItems(labels.toArray(new CharSequence[0]), (dialog, which) -> {
                    int action = actions.get(which);
                    switch (action) {
                        case ACTION_FAVORITE:
                            if (isFavorite) {
                                favorites.remove(entry.component);
                                notifyChanged(listener);
                            } else if (favorites.getFavorites().size() >= maxFavorites) {
                                // The home screen is full: the app warns and does not add.
                                Toast.makeText(context, R.string.favorites_limit_reached,
                                        Toast.LENGTH_SHORT).show();
                            } else {
                                favorites.add(entry);
                                notifyChanged(listener);
                            }
                            break;
                        case ACTION_INFO:
                            entry.showAppInfo(context);
                            break;
                        case ACTION_UNINSTALL:
                            entry.uninstall(context);
                            break;
                        default:
                            break;
                    }
                })
                .setOnDismissListener(dialog -> {
                    if (listener != null) {
                        listener.onMenuDismissed();
                    }
                })
                .show();
    }

    private static void notifyChanged(@Nullable Listener listener) {
        if (listener != null) {
            listener.onFavoritesChanged();
        }
    }
}
