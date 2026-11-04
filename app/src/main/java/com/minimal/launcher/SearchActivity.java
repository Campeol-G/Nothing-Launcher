package com.minimal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppMenu;
import com.minimal.launcher.apps.AppRepository;

import java.util.List;

/**
 * Search across every installed app, with a single result at a time: the app
 * that best answers the text, plus a count of the ones left out. Ranking is the
 * enter one, which is why "tk" finds TikTok.
 */
public final class SearchActivity extends AppCompatActivity implements AppMenu.Listener {

    /** Home already showed the preview and the screen must not slide up again. */
    private static final String EXTRA_ALREADY_ANIMATED = "minimal.launcher/SEARCH_ALREADY_ANIMATED";

    private EdgeGestureLayout root;
    private EditText search;
    private View resultBlock;
    private TextView result;
    private TextView more;
    private TextView emptyHint;
    private View resultScroll;
    private View resultContent;
    private RecentsGesture recentsGesture;
    private boolean firstEntry = true;

    /** The app the current result stands for. Source of truth for the click. */
    @Nullable
    private AppEntry match;

    /**
     * Which query the result on screen answers. Search is asynchronous: the
     * answer for "tk" can arrive after the one for "tikt", and the number
     * discards the old one instead of overwriting what the user sees now.
     */
    private int queryToken;

    /** Is the activity in the foreground? Only matters when the keyboard goes away. */
    private boolean resumed;

    /** Has the keyboard been visible on this screen before? Before that, it did not "go away". */
    private boolean keyboardSeen;
    /** The screen is already leaving. Two paths can ask for the exit almost together. */
    private boolean leaving;

    /** The screen is already in place: Home's preview did the entry animation. */
    @NonNull
    public static Intent intentAfterPreview(@NonNull Context context) {
        return new Intent(context, SearchActivity.class).putExtra(EXTRA_ALREADY_ANIMATED, true);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        root = findViewById(R.id.root);
        search = findViewById(R.id.search);
        resultBlock = findViewById(R.id.search_result_block);
        result = findViewById(R.id.search_result);
        more = findViewById(R.id.search_more);
        emptyHint = findViewById(R.id.search_empty_hint);
        resultScroll = findViewById(R.id.search_result_scroll);
        resultContent = findViewById(R.id.search_result_content);

        // The keyboard changes the result area's height; the fine position
        // adjustment has to be redone after the layout settles. The visible
        // block also reports when the text makes it taller or shorter.
        resultScroll.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                 oldLeft, oldTop, oldRight, oldBottom) ->
                positionResult());
        View.OnLayoutChangeListener visibleLayout = (v, left, top, right, bottom,
                                                      oldLeft, oldTop, oldRight, oldBottom) ->
                positionResult();
        resultBlock.addOnLayoutChangeListener(visibleLayout);
        emptyHint.addOnLayoutChangeListener(visibleLayout);

        // The keyboard is a precondition of this screen: it needs to know when it leaves.
        applyInsets();
        ThemeHelper.applySystemBars(this);

        ThemeHelper.paint(this, root, true);
        SearchScreenStyle.apply(this, root);

        // The screen comes up from the bottom, like a drawer; without this it
        // appeared in the middle of the gesture. Home's preview already did the
        // entry, so it skips the animation.
        boolean alreadyAnimated = getIntent().getBooleanExtra(EXTRA_ALREADY_ANIMATED, false);
        if (savedInstanceState == null && !alreadyAnimated) {
            SlideAnimation.enterFromBottom(root);
        }

        // Down closes search: the notification shade opens from the top edge; the
        // system band belongs to the upward drag, which disputes Home.
        root.setEdgeGesture(EdgeGestureLayout.DIRECTION_DOWN, resultScroll,
                EdgeGestureLayout.OnGestureListener.simple(this::closeBySliding));

        // The system back goes through the same path, with the animation.
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        closeBySliding();
                    }
                });

        // Here the horizontal gesture opens recents: the backward drag, which
        // would close search, becomes opening. Closing stays with back and the
        // downward gesture.
        ViewGroup previewHost = findViewById(R.id.preview_host);
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                update(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        search.setOnEditorActionListener((view, actionId, event) -> {
            boolean imeGo = actionId == EditorInfo.IME_ACTION_GO;
            boolean hardwareGo = event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (imeGo || hardwareGo) {
                launchMatch();
                return true;
            }
            return false;
        });

        result.setOnClickListener(v -> launchMatch());
        result.setOnLongClickListener(v -> {
            AppEntry current = match;
            if (current != null) {
                AppMenu.show(this, current, this, LauncherUtils.getMaxFavorites(this));
            }
            return true;
        });

        update("");
    }

    /**
     * The screen's insets, including the keyboard space. It is not recreated on
     * rotation: recalculating with the new orientation happens in
     * onConfigurationChanged.
     */
    private void applyInsets() {
        // The keyboard covers the screen in both orientations; reserving it only
        // in landscape left the result behind it in portrait.
        ThemeHelper.applyInsets(this, root, 26, 22, 10,
                this::onKeyboardVisibilityChanged, true);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Only the insets depend on orientation here. Not the typography: it measures the longest edge, the same in both orientations.
        applyInsets();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (firstEntry) {
            // The first entry may be animating (drawer) or may already have been
            // done by Home's preview. Clearing now would cut the animation.
            firstEntry = false;
        } else {
            recentsGesture.bind();
            recentsGesture.reset();
            root.setAlpha(1f);
        }
        focusSearchAndShowKeyboard();
    }

    @Override
    protected void onPause() {
        resumed = false;
        // Without closing the keyboard, recents show up over the new screen — the worst thing in a launcher, with a solid background.
        hideKeyboard();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // The window does not always have focus on the first onResume, and an
        // earlier showSoftInput request is dropped: repeating it here makes the
        // keyboard open.
        if (hasFocus) {
            focusSearchAndShowKeyboard();
        }
    }

    /**
     * Search focused and keyboard open. The old 200ms postDelayed "to let the
     * window settle" cost 200ms on every app switch; the keyboard is requested
     * immediately and repeated on the first draw, when the window is ready.
     */
    private void focusSearchAndShowKeyboard() {
        search.requestFocus();
        showKeyboard();
        search.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    private boolean done;

                    @Override
                    public void onGlobalLayout() {
                        if (done || isFinishing() || isDestroyed()) {
                            return;
                        }
                        done = true;
                        showKeyboard();
                        search.getViewTreeObserver()
                                .removeOnGlobalLayoutListener(this);
                    }
                });
    }

    /**
     * Requests the keyboard, always. The cause of the keyboard not coming up
     * along with it: the request used to be guarded by imm.isActive(view), which
     * returns true when the activity is already served by the IME, even with the
     * keyboard hidden.
     */
    private void showKeyboard() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) {
            imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /**
     * Closes the keyboard. Kept apart from showKeyboard because the two go
     * together: the screen opens with the keyboard and closes without it, on any
     * way out.
     */
    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null && search != null) {
            imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    // ------------------------------------------------------------- keyboard

    /**
     * The keyboard went away: the screen goes with it, whether through the
     * downward gesture or the back button. It only closes if the keyboard had
     * been visible and the activity has focus, otherwise opening an app would
     * close search.
     */
    private void onKeyboardVisibilityChanged(boolean visible) {
        if (visible) {
            keyboardSeen = true;
            return;
        }
        if (!keyboardSeen || !resumed || !hasWindowFocus()) {
            return;
        }
        closeBySliding();
    }

    /**
     * Closes the screen downward and only then really finishes: the animation has
     * to be the last thing before finish, otherwise Android cuts the screen. The
     * guard exists because back and the keyboard going away ask for the exit
     * together.
     */
    private void closeBySliding() {
        if (leaving) {
            return;
        }
        // G4: with animations off the scroll container must not hold the exit.
        if (!AnimationGate.deveAnimar(this)) {
            leaving = true;
            hideKeyboard();
            finish();
            return;
        }
        leaving = true;
        // Back can arrive in the middle of a side drag: without clearing, the
        // vertical exit would mix with the horizontal offset and the preview.
        recentsGesture.reset();
        SlideAnimation.exitToBottom(root, this::finish);
    }

    // -------------------------------------------------------------- result

    /**
     * Asks for the current text's result. Search is asynchronous: reading every
     * installed app costs half a second, and on the main thread the first key
     * was left waiting. The answer only counts if it is still the current query.
     */
    private void update(@NonNull String query) {
        int token = ++queryToken;
        AppRepository.get(this).searchAsync(query, matches -> {
            if (token != queryToken || isFinishing() || isDestroyed()) {
                return;
            }
            show(matches);
        });
    }

    /** Draws the ranked result: one app and the count of what was left out. */
    private void show(@NonNull List<AppEntry> matches) {
        if (matches.isEmpty()) {
            match = null;
            resultBlock.setVisibility(View.GONE);
            emptyHint.setVisibility(View.VISIBLE);
            emptyHint.setText(TextUtils.isEmpty(search.getText())
                    ? getString(R.string.search_idle_hint)
                    : getString(R.string.search_no_results));
            scheduleResultPosition();
            return;
        }

        match = matches.get(0);
        emptyHint.setVisibility(View.GONE);
        resultBlock.setVisibility(View.VISIBLE);
        result.setText(match.label);

        int others = matches.size() - 1;
        if (others == 0) {
            more.setVisibility(View.GONE);
        } else {
            // The "+N others" line counts the rest; without it search would look broken.
            more.setVisibility(View.VISIBLE);
            more.setText(others == 1
                    ? getString(R.string.search_more_one)
                    : getString(R.string.search_more_many, others));
        }
        scheduleResultPosition();
    }

    /**
     * The result is single: either the app block or the hint. Both share the same
     * position rule, so only one needs to be measured at a time.
     */
    private void scheduleResultPosition() {
        resultScroll.post(() -> {
            // G4: single result, no inner scroll — never offset the container.
            positionResult();
        });
    }

    /**
     * Puts the visible block as close to the center of the screen as possible,
     * but above the keyboard. The content area only grows when the block does not
     * fit; then the ScrollView takes over and the translation stays at zero.
     */
    private void positionResult() {
        if (resultScroll == null || resultContent == null || root == null
                || isFinishing() || isDestroyed()) {
            return;
        }
        View visible = resultBlock.getVisibility() == View.VISIBLE
                ? resultBlock
                : emptyHint.getVisibility() == View.VISIBLE ? emptyHint : null;
        if (visible == null) {
            return;
        }
        int contentHeight = visible.getHeight();
        int rootHeight = root.getHeight();
        if (contentHeight <= 0 || rootHeight <= 0) {
            // Not measured yet. The layout listeners call again once there is a
            // height; repeating through post here would only waste frames.
            return;
        }

        int availableTop = root.getPaddingTop() + resultScroll.getTop();
        int availableBottom = rootHeight - root.getPaddingBottom();
        int margin = ThemeHelper.dp(this, 16);
        SearchLayoutMath.Placement placement = SearchLayoutMath.place(
                availableTop, availableBottom, contentHeight, rootHeight / 2, margin);

        if (resultContent.getMinimumHeight() != placement.viewHeight) {
            resultContent.setMinimumHeight(placement.viewHeight);
        }
        if (visible == resultBlock) {
            resultBlock.setTranslationY(placement.translationY);
            emptyHint.setTranslationY(0f);
        } else {
            emptyHint.setTranslationY(placement.translationY);
            resultBlock.setTranslationY(0f);
        }
    }

    /** Opens the app the screen is showing. */
    private void launchMatch() {
        if (match != null) {
            match.launch(this);
        }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public void onFavoritesChanged() {
        // The displayed result still stands; only what the menu shows changes.
    }

    @Override
    public void onMenuDismissed() {
    }
}
