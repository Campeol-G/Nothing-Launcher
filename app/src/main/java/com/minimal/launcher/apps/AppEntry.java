package com.minimal.launcher.apps;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Launchable app, reduced to package, label and flattened component. The
 *  component is the stable identity: the label can change or repeat, the
 *  component cannot. */
public final class AppEntry {

    public final String packageName;
    public final String label;
    /** Flattened component, in the ComponentName.flattenToString() format. */
    public final String component;
    /** Lowercase, accent-free label, computed once. Normalizing on every keypress
     *  meant ~200 apps compiling a regex per character: search froze. */
    @NonNull
    public final String normalizedLabel;

    public AppEntry(@NonNull String packageName, @NonNull String label, @NonNull String component) {
        this.packageName = packageName;
        this.label = label;
        this.component = component;
        this.normalizedLabel = AppSearch.normalize(label);
    }

    /** Rebuilds the entry from the stored component. Returns null if the app is gone. */
    @Nullable
    public static AppEntry fromComponent(@NonNull Context context, @NonNull String flattened) {
        PackageManager pm = context.getPackageManager();
        ComponentName name = ComponentName.unflattenFromString(flattened);
        if (name == null) {
            return null;
        }
        try {
            return new AppEntry(
                    name.getPackageName(),
                    pm.getActivityInfo(name, 0).loadLabel(pm).toString(),
                    flattened);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @Nullable
    public static AppEntry fromActivityInfo(@NonNull Context context,
                                            @NonNull android.content.pm.ResolveInfo info) {
        PackageManager pm = context.getPackageManager();
        String label;
        try {
            label = info.loadLabel(pm).toString();
        } catch (Exception e) {
            label = info.activityInfo.applicationInfo.loadLabel(pm).toString();
        }
        return new AppEntry(
                info.activityInfo.packageName,
                label,
                new ComponentName(info.activityInfo.packageName, info.activityInfo.name).flattenToString());
    }

    /** Opens the favorited activity; if it no longer exists, falls back to the
     *  whole app instead of doing nothing. */
    public void launch(@NonNull Context context) {
        PackageManager pm = context.getPackageManager();
        ComponentName name = ComponentName.unflattenFromString(component);

        if (name != null) {
            Intent exact = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(name);
            exact.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            if (start(context, exact)) {
                return;
            }
        }

        Intent fallback = pm.getLaunchIntentForPackage(packageName);
        if (fallback == null) {
            fallback = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(packageName);
        }
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        start(context, fallback);
    }

    private static boolean start(@NonNull Context context, @NonNull Intent intent) {
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException ignored) {
            // App removed between the listing and the tap: silent, as expected.
            return false;
        }
    }

    /** Opens the app details screen in the system Settings. */
    public void showAppInfo(@NonNull Context context) {
        try {
            context.startActivity(new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException ignored) {
        }
    }

    /** Opens the uninstaller. Returns false if the system does not offer one. */
    public boolean uninstall(@NonNull Context context) {
        Intent intent = new Intent(
                Intent.ACTION_DELETE,
                android.net.Uri.fromParts("package", packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (intent.resolveActivity(context.getPackageManager()) == null) {
            return false;
        }
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AppEntry)) {
            return false;
        }
        return component.equals(((AppEntry) other).component);
    }

    @Override
    public int hashCode() {
        return component.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return label;
    }
}
