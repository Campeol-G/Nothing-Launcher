package com.minimal.launcher.apps;

import android.view.View;

import androidx.annotation.NonNull;

/** What the screen needs to know about what the user did on a list item. */
public interface AppListCallback {

    /** Short tap. */
    void onAppClick(@NonNull AppEntry entry);

    /** Long press: returns true if the item consumed the touch and the list should open the menu. */
    boolean onAppLongClick(@NonNull View itemView, @NonNull AppEntry entry);
}
