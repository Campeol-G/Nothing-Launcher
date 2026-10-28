package com.minimal.launcher.settings;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.GestureSettings;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.PrefsBackup;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.WallpaperHelper;
import com.minimal.launcher.rotinas.Modo;
import com.minimal.launcher.rotinas.RotinasActivity;
import com.minimal.launcher.rotinas.RotinasStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Settings inside the launcher, in the same style: text only, no icons.
 *
 * Every choice changes the main screen, so the activity recreates itself instead
 * of having a "the screen below refreshes itself" mechanism.
 */
public final class SettingsActivity extends AppCompatActivity {

  /** The file is chosen by the person, outside the app: the backup survives any
   *  device cleanup. */
  private final ActivityResultLauncher<String> exportLauncher =
      registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"),
          this::writeBackup);

  private final ActivityResultLauncher<String[]> importLauncher =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::readBackup);

  private Prefs prefs;
  private SettingsUi ui;
  private RecentsGesture recentsGesture;
  private LinearLayout rows;

  @Override
  protected void onCreate(@Nullable Bundle savedInstanceState) {
    ThemeHelper.applyNightMode(this);
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_settings);

    prefs = new Prefs(this);
    ui = new SettingsUi(this);

    EdgeGestureLayout root = findViewById(R.id.root);
    ViewGroup previewHost = findViewById(R.id.preview_host);
    rows = findViewById(R.id.settings_rows);
    ThemeHelper.applyInsets(this, root, 26, 30, 18);
    ThemeHelper.applySystemBars(this);
    ThemeHelper.paint(this, root, false);

    TextView title = findViewById(R.id.settings_title);
    title.setTypeface(FontCombo.getTitleFont(this));
    title.setTextSize(TypedValue.COMPLEX_UNIT_PX,
        getResources().getDimension(R.dimen.settings_title_size));

    // After every findViewById: the preview inflates a tree with repeated ids and
    // must not steal this screen's root.
    recentsGesture = new RecentsGesture(this, root, previewHost);
    recentsGesture.bind();
  }

  @Override
  protected void onResume() {
    super.onResume();
    // Coming back from recents leaves the root offset; the direction may have
    // changed through an imported backup while this screen was stopped.
    recentsGesture.bind();
    recentsGesture.reset();
    // Rebuilding is the shortest way to reflect the new gestures summary and any
    // restored preference.
    rows.removeAllViews();
    buildRows(rows);
  }

  private void buildRows(@NonNull LinearLayout rows) {
    rows.addView(ui.option(getString(R.string.settings_color_combo_title),
        colorComboLabel(prefs.getColorCombo()),
        () -> ui.chooseSingle(
            getString(R.string.settings_color_combo_title),
            colorComboLabels(),
            prefs.getColorCombo(),
            value -> {
              prefs.setColorCombo(value);
              recreate();
            })));

    rows.addView(ui.option(getString(R.string.settings_font_combo_title),
        fontComboLabel(prefs.getFontCombo()),
        () -> ui.chooseSingle(
            getString(R.string.settings_font_combo_title),
            fontComboLabels(),
            prefs.getFontCombo(),
            value -> {
              prefs.setFontCombo(value);
              recreate();
            })));

        rows.addView(ui.option(getString(R.string.settings_dominant_hand_title),
                handLabel(prefs.getDominantHand()),
                () -> ui.chooseSingle(
                        getString(R.string.settings_dominant_hand_title),
                        new String[]{getString(R.string.hand_left),
                                getString(R.string.hand_right),
                                getString(R.string.hand_center)},
                        handIndex(prefs.getDominantHand()),
                        index -> {
                            prefs.setDominantHand(index == 0 ? Prefs.ALIGN_LEFT
                                    : index == 1 ? Prefs.ALIGN_RIGHT : Prefs.ALIGN_CENTER);
                            recreate();
                        })));

        rows.addView(ui.option(getString(R.string.settings_clock_format_title),
                Prefs.CLOCK_STACKED.equals(prefs.getClockFormat())
                        ? getString(R.string.clock_format_stacked)
                        : getString(R.string.clock_format_line),
                () -> ui.chooseSingle(
                        getString(R.string.settings_clock_format_title),
                        new String[]{getString(R.string.clock_format_stacked),
                                getString(R.string.clock_format_line)},
                        Prefs.CLOCK_STACKED.equals(prefs.getClockFormat()) ? 0 : 1,
                        index -> {
                            prefs.setClockFormat(index == 0
                                    ? Prefs.CLOCK_STACKED : Prefs.CLOCK_LINE);
                            recreate();
                        })));

        rows.addView(ui.option(getString(R.string.settings_date_format_title),
                Prefs.DATE_NUMERIC.equals(prefs.getDateFormat())
                        ? getString(R.string.date_format_numeric)
                        : getString(R.string.date_format_extended),
                () -> ui.chooseSingle(
                        getString(R.string.settings_date_format_title),
                        new String[]{getString(R.string.date_format_extended),
                                getString(R.string.date_format_numeric)},
                        Prefs.DATE_NUMERIC.equals(prefs.getDateFormat()) ? 1 : 0,
                        index -> {
                            prefs.setDateFormat(index == 1
                                    ? Prefs.DATE_NUMERIC : Prefs.DATE_EXTENDED);
                            recreate();
                        })));


    rows.addView(ui.option(getString(R.string.settings_font_size_title),
        fontSizeLabel(prefs.getFontScale()),
        () -> {
          String[] labels = new String[Prefs.FONT_SCALES.length];
          String[] keys = new String[Prefs.FONT_SCALES.length];
          for (int index = 0; index < Prefs.FONT_SCALES.length; index++) {
            labels[index] = fontSizeLabel(Prefs.FONT_SCALES[index]);
            keys[index] = String.valueOf(Prefs.FONT_SCALES[index]);
          }
          ui.chooseSingle(getString(R.string.settings_font_size_title), labels,
              closestFontScaleIndex(prefs.getFontScale()),
              index -> {
                prefs.setFontScale(Float.parseFloat(keys[index]));
                recreate();
              });
        }));

    rows.addView(ui.option(getString(R.string.settings_gestures_title),
        gesturesSummary(),
        () -> startActivity(new Intent(this, GestureSettingsActivity.class))));

    rows.addView(ui.option(getString(R.string.settings_rotinas_title),
        rotinasSummary(),
        () -> startActivity(new Intent(this, RotinasActivity.class))));

    rows.addView(ui.toggle(getString(R.string.settings_wallpaper_title),
        getString(R.string.settings_wallpaper_summary),
        prefs.isWallpaperFollowingColor(),
        enabled -> {
          prefs.setWallpaperFollowingColor(enabled);
          // Repaints right away: the item exists to see the effect.
          WallpaperHelper.applyIfNeeded(this);
          recreate();
        }));

    rows.addView(ui.option(getString(R.string.settings_export_title),
        getString(R.string.settings_export_summary),
        () -> exportLauncher.launch("nothing-launcher.txt")));

    rows.addView(ui.option(getString(R.string.settings_import_title),
        getString(R.string.settings_import_summary),
        () -> importLauncher.launch(new String[] {"text/plain", "application/octet-stream", "*/*"})));
  }

  // ---------------------------------------------------------------- backup

  private void writeBackup(@Nullable Uri file) {
    if (file == null) {
      return;
    }
    try (OutputStream out = getContentResolver().openOutputStream(file)) {
      if (out == null) {
        throw new IOException("no stream");
      }
      PrefsBackup.exportTo(this, out);
      notify(R.string.settings_export_done);
    } catch (IOException e) {
      notify(R.string.settings_export_failed);
    }
  }

  private void readBackup(@Nullable Uri file) {
    if (file == null) {
      return;
    }
    int keyCount;
    try (InputStream in = getContentResolver().openInputStream(file)) {
      if (in == null) {
        throw new IOException("no stream");
      }
      keyCount = PrefsBackup.importFrom(this, in);
    } catch (IOException e) {
      notify(R.string.settings_import_failed);
      return;
    }
    if (keyCount == 0) {
      notify(R.string.settings_import_failed);
      return;
    }
    // The stored wallpaper is the imported preference's, and the screen changes
    // color.
    WallpaperHelper.applyIfNeeded(this);
    // An imported schedule may have to be on right now. The state of what was
    // applied lives in a file, out of the preferences, exactly so that an import
    // cannot leave the phone silent with nobody to undo it.
    Modo.invalidarCache();
    Modo.atualizar(this);
    notify(R.string.settings_import_done);
    recreate();
  }

  private void notify(int message) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
  }

  // --------------------------------------------------------------- labels

  /** How many blocks the schedule has and whether routines are on. */
  private String rotinasSummary() {
    int blocos = new RotinasStore(this).agendaAtiva().perfis().size();
    String estado = getString(prefs.isRotinasLigadas()
        ? R.string.rotinas_state_on : R.string.rotinas_state_off);
    if (blocos == 0) {
      return getString(R.string.rotinas_summary_state_none, estado);
    }
    return blocos == 1
        ? getString(R.string.rotinas_summary_state_one, estado)
        : getString(R.string.rotinas_summary_state_blocks, estado, blocos);
  }

  private String gesturesSummary() {
    // The summary is a sentence; the dialog labels are the ones that start with a
    // capital letter.
    return getString(R.string.settings_gestures_summary,
        lowercaseFirst(recentsLabel(prefs.getGestureRecents())),
        lowercaseFirst(searchLabel(prefs.getGestureSearch())));
  }

  private String lowercaseFirst(String text) {
    return text.isEmpty()
        ? text
        : Character.toLowerCase(text.charAt(0)) + text.substring(1);
  }

  private String recentsLabel(@NonNull GestureSettings.Horizontal value) {
    switch (value) {
      case LEFT:
        return getString(R.string.gesture_left);
      case RIGHT:
        return getString(R.string.gesture_right);
      default:
        return getString(R.string.gesture_both_short);
    }
  }

  private String searchLabel(@NonNull GestureSettings.Vertical value) {
    switch (value) {
      case UP:
        return getString(R.string.gesture_up);
      case DOWN:
        return getString(R.string.gesture_down);
      default:
        return getString(R.string.gesture_both_short);
    }
  }

  private String[] colorComboLabels() {
    return new String[] {
        getString(R.string.color_combo_1), getString(R.string.color_combo_2),
        getString(R.string.color_combo_3), getString(R.string.color_combo_4),
        getString(R.string.color_combo_5), getString(R.string.color_combo_6),
        getString(R.string.color_combo_7), getString(R.string.color_combo_8),
        getString(R.string.color_combo_9), getString(R.string.color_combo_10),
        getString(R.string.color_combo_11),
    };
  }

  private String colorComboLabel(int index) {
    String[] labels = colorComboLabels();
    return labels[clamp(index, labels.length)];
  }

  private String[] fontComboLabels() {
    return new String[] {
        getString(R.string.font_combo_1), getString(R.string.font_combo_2),
        getString(R.string.font_combo_3), getString(R.string.font_combo_4),
        getString(R.string.font_combo_5), getString(R.string.font_combo_6),
        getString(R.string.font_combo_7), getString(R.string.font_combo_8),
    };
  }

  private String fontComboLabel(int index) {
    String[] labels = fontComboLabels();
    return labels[clamp(index, labels.length)];
  }

  private String handLabel(String dominantHand) {
    if (Prefs.ALIGN_CENTER.equals(dominantHand)) {
      return getString(R.string.hand_center);
    }
    return Prefs.ALIGN_RIGHT.equals(dominantHand)
        ? getString(R.string.hand_right)
        : getString(R.string.hand_left);
  }

  private int handIndex(String dominantHand) {
    if (Prefs.ALIGN_CENTER.equals(dominantHand)) {
      return 2;
    }
    return Prefs.ALIGN_RIGHT.equals(dominantHand) ? 1 : 0;
  }

  /**
   * Font size labels, in the same order as Prefs.FONT_SCALES.
   *
   * This list is what ties the two together: a new size without a label, or a
   * label without a size, shows an unnamed item in the picker.
   */
  private static final int[] FONT_SIZE_LABELS = {
      R.string.font_size_small,   // Minimum
      R.string.font_size_medium,  // Small
      R.string.font_size_large,   // Medium
      R.string.font_size_huge,    // Large
      R.string.font_size_giant,   // Extra large
  };

  private String fontSizeLabel(float scale) {
    int best = closestFontScaleIndex(scale);
    return getString(FONT_SIZE_LABELS[Math.max(0, Math.min(FONT_SIZE_LABELS.length - 1, best))]);
  }

  private int closestFontScaleIndex(float scale) {
    int best = 0;
    float bestDistance = Math.abs(Prefs.FONT_SCALES[0] - scale);
    for (int index = 1; index < Prefs.FONT_SCALES.length; index++) {
      float distance = Math.abs(Prefs.FONT_SCALES[index] - scale);
      if (distance < bestDistance) {
        bestDistance = distance;
        best = index;
      }
    }
    return best;
  }

  private static int clamp(int index, int length) {
    return Math.max(0, Math.min(length - 1, index));
  }
}
