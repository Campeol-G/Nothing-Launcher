package com.minimal.launcher.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Single source of launchable apps and of default app resolution. Cache invalidated
 *  only by PackageChangeReceiver: half a second per mount, off the main thread, on a
 *  single queue so search and reload do not compete. */
public final class AppRepository {

    private static volatile AppRepository instance;

    private final Context appContext;
    private final PackageManager packageManager;

    /** Single queue: building the list and ranking happen there, never on the main thread. */
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "app-list");
        thread.setDaemon(true);
        return thread;
    });

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    @Nullable
    private List<AppEntry> cache;

    private AppRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.packageManager = this.appContext.getPackageManager();
    }

    public static AppRepository get(Context context) {
        AppRepository local = instance;
        if (local == null) {
            synchronized (AppRepository.class) {
                local = instance;
                if (local == null) {
                    local = new AppRepository(context);
                    instance = local;
                }
            }
        }
        return local;
    }

    public void invalidate() {
        synchronized (this) {
            cache = null;
        }
    }

    /** Gets the list ready before it is requested: the work runs while the home
     *  screen is visible, not with the user's finger already typing. */
    public void preload() {
        WORKER.execute(() -> {
            try {
                getAllApps();
            } catch (RuntimeException ignored) {
                // A failure here means an app being uninstalled mid-read: search
                // shows "no apps found" instead of the process dying.
            }
        });
    }

    /** Queues on the single queue and delivers the result on the main thread. If the
     *  background task throws, onMain is not called and the exception dies here: a read
     *  failure must not become a blank screen. */
    public void executeAsync(@NonNull Runnable background, @NonNull Runnable onMain) {
        WORKER.execute(() -> {
            try {
                background.run();
            } catch (RuntimeException ignored) {
                return;
            }
            MAIN.post(onMain);
        });
    }

    /** Asynchronous search: reading and ranking happen inside the task, so the caller
     *  never waits. */
    public void searchAsync(@NonNull String query, @NonNull AppSearch.Callback callback) {
        WORKER.execute(() -> MAIN.post(() -> callback.onMatches(rankQuietly(query))));
    }

    /** Ranks without stalling the queue of whoever is waiting: an app uninstalled
     *  mid-read returns an empty list instead of freezing typing. */
    @NonNull
    private List<AppEntry> rankQuietly(@NonNull String query) {
        try {
            return AppSearch.rank(query, getAllApps());
        } catch (RuntimeException e) {
            return Collections.emptyList();
        }
    }

    /** Every app with a LAUNCHER intent, in alphabetical order, without icons. */
    public List<AppEntry> getAllApps() {
        synchronized (this) {
            if (cache != null) {
                return cache;
            }
            List<AppEntry> result = loadAllApps();
            cache = result;
            return result;
        }
    }

    private List<AppEntry> loadAllApps() {
        List<ResolveInfo> resolved = packageManager.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                0);
        List<AppEntry> result = new ArrayList<>(resolved.size());
        for (ResolveInfo info : resolved) {
            AppEntry entry = AppEntry.fromActivityInfo(appContext, info);
            if (entry != null) {
                result.add(entry);
            }
        }
        Collections.sort(result, byLabel());
        return Collections.unmodifiableList(result);
    }

    private static Comparator<AppEntry> byLabel() {
        // Collator sorts accents and case the way the user expects, unlike
        // String.compareToIgnoreCase.
        final Collator collator = Collator.getInstance(Locale.getDefault());
        collator.setStrength(Collator.SECONDARY);
        return (left, right) -> {
            int result = collator.compare(left.label, right.label);
            if (result != 0) {
                return result;
            }
            result = collator.compare(left.packageName, right.packageName);
            return result != 0 ? result : left.component.compareTo(right.component);
        };
    }

    /** Flattened component of the Settings app, or null. */
    @Nullable
    public String resolveSettingsApp() {
        return resolve(new Intent(Settings.ACTION_SETTINGS));
    }

    /** Flattened component of a camera app, or null. */
    @Nullable
    public String resolveCameraApp() {
        String camera = resolve(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        return camera != null ? camera : resolve(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
    }

    /** Flattened component of the dialer, or null. */
    @Nullable
    public String resolveDialerApp() {
        return resolve(new Intent(Intent.ACTION_DIAL));
    }

    /** Resolves by implicit intent. With no handler it returns null: the caller
     *  decides what to do instead of inventing a fixed package. */
    @Nullable
    private String resolve(Intent intent) {
        ResolveInfo info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        ActivityInfo activityInfo = info != null ? info.activityInfo : null;
        if (activityInfo == null) {
            return null;
        }
        return new ComponentName(activityInfo.packageName, activityInfo.name).flattenToString();
    }

    /** Is there an uninstaller for this package? Used to hide the menu entry. */
    public boolean canUninstall(String packageName) {
        Intent intent = new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null));
        return intent.resolveActivity(packageManager) != null;
    }
}
