package com.minimal.launcher.recents;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.LauncherUtils;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsVerticalGesture;
import com.minimal.launcher.SlideAnimation;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.rotinas.Modo;

import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Recently used apps, in text only.
 *
 * No icon and no thumbnail, like the home screen. The X is the only difference:
 * killing the app is what it tries underneath, and it may not happen. An app
 * outside the launcher's list and without usage-data permission: the screen says
 * how to get it.
 */
public final class RecentAppsActivity extends AppCompatActivity
        implements RecentListAdapter.Callback, RecentAppsSource.Callback,
        EdgeGestureLayout.SideGestureBlocker {

    /** The Shizuku app, so the notice leads straight to its screen. */
    private static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";

    /**
     * A third of the row, not ItemTouchHelper's default half: crossing half to
     * confirm something already decided is asking for commander precision. It is
     * not so low that a scrolling drag dismisses.
     */
    private static final float DISMISS_THRESHOLD = 0.35f;

    /**
     * From which side the screen enters when it was opened by a drag: the side it
     * enters from, not the finger's direction — whoever builds the intent does the
     * conversion.
     */
    private static final String EXTRA_SIDE = "minimal.launcher/SIDE";
    private static final int SIDE_NONE = 0;
    private static final int SIDE_LEFT = 1;
    private static final int SIDE_RIGHT = 2;

    /** The source screen's preview already did the entry; do not repeat the animation. */
    private static final String EXTRA_ALREADY_ANIMATED = "minimal.launcher/RECENTS_ALREADY_ANIMATED";

    /**
     * @param dragDirection EdgeGestureLayout.DIRECTION_RIGHT when the finger went
     *                      right; the screen enters from the left.
     */
    @NonNull
    public static Intent intentEnteringFrom(@NonNull Context context, int dragDirection) {
        return new Intent(context, RecentAppsActivity.class)
                .putExtra(EXTRA_SIDE, dragDirection == EdgeGestureLayout.DIRECTION_RIGHT
                        ? SIDE_LEFT : SIDE_RIGHT);
    }

    /** The preview already showed the screen; the real activity enters without its own animation. */
    @NonNull
    public static Intent intentAfterPreview(@NonNull Context context, int dragDirection) {
        return intentEnteringFrom(context, dragDirection).putExtra(EXTRA_ALREADY_ANIMATED, true);
    }

    /**
     * DismissedStore and ShizukuTaskKiller are born in onCreate, not in a field
     * initializer: an initializer runs before the Context is attached, and the
     * store's getApplicationContext() would return null.
     */
    private ShizukuTaskKiller killer;
    private Prefs prefs;
    private DismissedStore dismissedStore;

    private EdgeGestureLayout root;
    private RecyclerView list;
    private View hintScroll;
    private TextView hint;
    private TextView clearAll;
    private RecentListAdapter adapter;
    private RecentsVerticalGesture verticalGesture;

    /**
     * Which read the screen is showing: every onResume queues a read, and without
     * this number an old read can arrive after the X and put back the row the user
     * just removed.
     */
    private int loadToken;

    /**
     * From which side the screen entered, so going back leaves through the same
     * side. Kept even without an animation: a system shortcut also needs to know
     * the side.
     */
    private int entrySide = SIDE_NONE;

    /** The first return may be in the middle of the entry animation. */
    private boolean firstEntry = true;

    /**
     * The apps the screen shows, so "clear all" knows what to kill. It is not the
     * adapter's list: it has no footer entry.
     */
    private final List<AppEntry> shown = new ArrayList<>();

    /**
     * Where the list sits on screen, to convert the touch into its coordinates.
     * Reused because the list does not move between a DOWN and the drag it starts.
     */
    private final int[] listOrigin = new int[2];

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recent_apps);

        root = findViewById(R.id.root);
        list = findViewById(R.id.recent_apps_list);
        hintScroll = findViewById(R.id.recent_hint_scroll);
        hint = findViewById(R.id.recent_hint);
        clearAll = findViewById(R.id.recent_clear_all);
        prefs = new Prefs(this);
        dismissedStore = new DismissedStore(this);
        killer = new ShizukuTaskKiller(getPackageName());

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        // Up opens search; down closes. In the center, the list scrolls first; at
        // the edges, pulling up opens search even with a full list.
        ViewGroup previewHost = findViewById(R.id.preview_host);
        verticalGesture = new RecentsVerticalGesture(this, root, previewHost,
                this::exitDownward);
        verticalGesture.bind(list);

        // The horizontal drag closes, both ways: the exact inverse of the gesture
        // that opened the screen. Closing does not depend on the opening
        // preference.
        root.setSideGesture(true, true, new EdgeGestureLayout.OnGestureListener() {
            @Override
            public void onGestureComplete(int direction) {
                exitToward(direction);
            }
        });

        // ...but only where there is no app. Decided on DOWN, not on every MOVE:
        // the gesture's owner is where the finger started.
        root.setSideGestureBlocker(this);

        // Android back closes the screen through the same side it entered from.
        // Without this it is a hard cut in the middle of a launcher that slides.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Entered from the left, leaves to the right: the same fold as
                // both ends. With no side, it leaves to the right.
                exitToward(entrySide == SIDE_RIGHT
                        ? EdgeGestureLayout.DIRECTION_LEFT
                        : EdgeGestureLayout.DIRECTION_RIGHT);
            }
        });

        // If it came from a drag, the screen enters sliding from the side opposite
        // the finger. When it came from the preview, that already did this entry.
        entrySide = getIntent().getIntExtra(EXTRA_SIDE, SIDE_NONE);
        boolean alreadyAnimated = getIntent().getBooleanExtra(EXTRA_ALREADY_ANIMATED, false);
        if (savedInstanceState == null && !alreadyAnimated) {
            animateEntry(getIntent());
        }

        LinearLayoutManager lines = new LinearLayoutManager(this);
        // The list rises from the button, not from the top: without this the first
        // app is born glued to the status bar.
        lines.setStackFromEnd(true);
        list.setLayoutManager(lines);
        list.setAdapter(adapter = new RecentListAdapter(this, new ArrayList<>(), this));

        // The drag that dismisses the row lives in the RecyclerView: without the
        // refusal both listen to the same drag and the screen closes along with the
        // row.
        enableSwipeToDismiss();

        // The footer and the hint use the same style as the app rows: font and
        // color at runtime, as the adapter does.
        int foreground = ThemeHelper.getHomeForegroundColor(this);
        float scale = LauncherUtils.getFontScale(this);
        for (TextView footer : new TextView[]{clearAll, hint}) {
            footer.setTypeface(FontCombo.getInterfaceFont(this));
            footer.setTextColor(foreground);
        }
        clearAll.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.recent_clear_all_size) * scale);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.recent_hint_size) * scale);

        // "Clear all" is a fixed view, not a row: same touch area every time.
        clearAll.setOnClickListener(v -> onClearAll());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstEntry) {
            // The first return may be in the middle of the entry animation; the
            // preview already left the screen in place when it came from the
            // gesture.
            firstEntry = false;
        } else {
            verticalGesture.reset();
            root.setAlpha(1f);
            // G2: clear any exit offset synchronously so the next gesture is accepted at once.
            root.setTranslationX(0f);
            root.setTranslationY(0f);
        }
        // Re-read on every return: the list belongs to the system, and the last
        // few minutes of usage is exactly what changes while the screen is closed.
        final int token = ++loadToken;
        // Consent goes out as soon as the screen opens, not on the first X.
        killer.requestPermission();
        RecentAppsSource.loadAsync(this, (entries, shizukuMissing) -> {
            // A read that is no longer current restores nothing: otherwise it
            // brings back the row the X just removed.
            if (token != loadToken || isFinishing() || isDestroyed()) {
                return;
            }
            onLoaded(entries, shizukuMissing);
        });
    }

    // --------------------------------------------------------------- list

    @Override
    public void onLoaded(@NonNull List<AppEntry> entries, boolean shizukuMissing) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (shizukuMissing) {
            // Without Shizuku there is no task list, and the old list is worth
            // nothing: hide it, otherwise the person reads "nothing open" and the
            // notice at the same time.
            shown.clear();
            adapter.setItems(new ArrayList<>());
            list.setVisibility(View.GONE);
            clearAll.setVisibility(View.GONE);
            showHint(R.string.recent_shizuku_required, this::openShizuku);
            return;
        }
        shown.clear();
        // An app the routine hides is not in this list either: the screen shows
        // what can be returned to, and a hidden app cannot.
        Modo.Permissao permissao = Modo.agora(this);
        for (AppEntry entry : entries) {
            if (permissao.permitido(entry.packageName)) {
                shown.add(entry);
            }
        }
        publish();
    }

    private void publish() {
        // The list has no "Clear all" row: it is a fixed view in the footer.
        adapter.setItems(shown);
        list.setVisibility(View.VISIBLE);
        updateFooter();
    }

    /**
     * The screen footer, which is a function of the list and nothing else. With
     * no app at all, "Clear all" disappears — clearing an empty list is not an
     * action, it is a button that lies. Outside publish() because onDismiss
     * republishing there would cancel the exit animation.
     */
    private void updateFooter() {
        if (shown.isEmpty()) {
            // An empty list is a real state, and it is not actionable.
            clearAll.setVisibility(View.GONE);
            showHint(R.string.recent_empty, null);
        } else {
            clearAll.setVisibility(View.VISIBLE);
            hideHint();
        }
    }

    /**
     * @param action is there something to do? Then the line opens something. An
     *               informational line alone cannot open the wrong screen.
     */
    private void showHint(int text, @Nullable Runnable action) {
        boolean link = action != null;
        hint.setText(text);
        // The listener comes before setClickable: setOnClickListener(null) turns
        // the CLICKABLE flag back on, and the sentence would be clickable again.
        hint.setOnClickListener(link ? v -> action.run() : null);
        hint.setClickable(link);
        hint.setFocusable(link);
        // The touch background only on what is a link: information that lights up
        // when touched is a button with a sentence's name.
        hint.setBackground(link ? ripple() : null);
        // Dimmed only when it is information; with an action, it is the screen's
        // only instruction.
        hint.setAlpha(link ? 1f : 0.7f);
        hintScroll.setVisibility(View.VISIBLE);
        hint.setVisibility(View.VISIBLE);
        // With no apps, the tip is what can scroll. With apps, the list still
        // rules the gesture.
        verticalGesture.bind(shown.isEmpty() ? hintScroll : list);
    }

    /** selectableItemBackground is resolved by the theme; it does not exist as a resource. */
    @Nullable
    private android.graphics.drawable.Drawable ripple() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId != 0
                ? androidx.core.content.ContextCompat.getDrawable(this, value.resourceId)
                : null;
    }

    private void hideHint() {
        hint.setVisibility(View.GONE);
        hintScroll.setVisibility(View.GONE);
        hint.setOnClickListener(null);
        hint.setBackground(null);
        list.setVisibility(View.VISIBLE);
        verticalGesture.bind(list);
    }

    /**
     * Opening Shizuku is the only way for the screen to have a list: there is no
     * reading a third-party app's tasks without it. Pointing to Shizuku is a tap
     * on the text line, not a button.
     */
    private void openShizuku() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:" + SHIZUKU_PACKAGE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException noSuchScreen) {
            // ROM without that settings screen: the text line already says what to
            // do.
        }
    }

    // -------------------------------------------------------------- touches

    @Override
    public void onAppClick(@NonNull AppEntry entry) {
        entry.launch(this);
    }

    @Override
    public void onDismiss(@NonNull AppEntry entry, int position) {
        // The dismissal goes first: it is what takes the app off the list and
        // survives the lack of Shizuku. The instant is the monotonic clock's: a
        // reopened app has a newer task and comes back on its own.
        dismissedStore.dismiss(entry.packageName, android.os.SystemClock.elapsedRealtime());
        shown.remove(entry);
        RecentAppsSource.removeFromCache(entry.packageName);
        adapter.removeAt(position);
        updateFooter();
        killOffMainThread(() -> killer.kill(entry.packageName));
    }

    // -------------------------------------------------------------- gesture

    /**
     * Swipe that dismisses the row, both ways. It is the same path as the X, and
     * both on purpose: the X is the target the finger finds without looking. It
     * only dismisses, it does not reorder: the row order is the system's.
     */
    private void enableSwipeToDismiss() {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // The position comes from the holder, not from the gesture: between
                // the drag and this callback the list may have scrolled.
                int position = viewHolder.getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || position >= shown.size()) {
                    return;
                }
                onDismiss(shown.get(position), position);
            }

            @Override
            public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
                return DISMISS_THRESHOLD;
            }
        }).attachToRecyclerView(list);
    }

    /**
     * Does the side drag belong to this screen, or to an app? It answers on DOWN,
     * when it is still known where the finger started. findChildViewUnder returns
     * null on what is not a row: the empty space above, because the list grows
     * from the bottom up, and the padding breathing room.
     */
    @Override
    public boolean hasAppAt(float rawX, float rawY) {
        list.getLocationOnScreen(listOrigin);
        return list.findChildViewUnder(rawX - listOrigin[0], rawY - listOrigin[1]) != null;
    }

    /**
     * The screen enters from the side opposite the finger: dragged right, it comes
     * from the left, and the animation only confirms the side the eye already
     * knows. With no drag at the origin, no animation — sliding on its own is
     * decoration.
     */
    private void animateEntry(@NonNull Intent from) {
        if (!com.minimal.launcher.AnimationGate.deveAnimar(this)) {
            entrySide = from.getIntExtra(EXTRA_SIDE, SIDE_NONE);
            return;
        }
        entrySide = from.getIntExtra(EXTRA_SIDE, SIDE_NONE);
        if (entrySide == SIDE_NONE) {
            return;
        }
        SlideAnimation.enterFromSide(root,
                entrySide == SIDE_LEFT
                        ? SlideAnimation.SIDE_LEFT : SlideAnimation.SIDE_RIGHT);
    }

    /** The screen leaves in the finger's direction, through the same path as opening, reversed. */
    private void exitToward(int direction) {
        if (!com.minimal.launcher.AnimationGate.deveAnimar(this)) {
            finish();
            return;
        }
        SlideAnimation.exitToSide(root, direction, this::finish);
    }

    /** Goes down to close, with the same animation search uses. */
    private void exitDownward() {
        if (!com.minimal.launcher.AnimationGate.deveAnimar(this)) {
            finish();
            return;
        }
        SlideAnimation.exitToBottom(root, this::finish);
    }

    /** The screen footer calls this. It does not come from the adapter: the button left the list. */
    public void onClearAll() {
        List<String> packages = new ArrayList<>(shown.size());
        for (AppEntry entry : shown) {
            packages.add(entry.packageName);
        }
        dismissedStore.clear();
        shown.clear();
        RecentAppsSource.clearCache();
        publish();
        killOffMainThread(() -> killer.killAll(packages));
    }

    /**
     * Kills off the main thread: Shizuku's `newProcess` is a blocking binder
     * transaction, and "clear all" would make one per app. The caller removes the
     * row first, because killing is the bonus and the visible answer does not wait
     * for it.
     */
    private void killOffMainThread(@NonNull Runnable kill) {
        AppRepository.get(this).executeAsync(kill, () -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!killer.isAvailable()) {
                // They left the list but keep running: that is what the X promises.
                showHint(R.string.recent_shizuku_missing, null);
            }
        });
    }
}
