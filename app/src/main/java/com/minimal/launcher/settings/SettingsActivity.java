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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Configurações dentro do launcher, no mesmo estilo: só texto, sem ícones.
 *
 * Cada escolha altera a tela principal, então a activity se recria em vez de
 * existir um mecanismo de "a tela de baixo se atualize".
 */
public final class SettingsActivity extends AppCompatActivity {

  /** O arquivo é escolhido pela pessoa, fora do app: o backup sobrevive a
   *  qualquer limpeza do aparelho. */
  private final ActivityResultLauncher<String> exportar =
      registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"),
          this::gravar);

  private final ActivityResultLauncher<String[]> importar =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::ler);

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

    // Depois de todos os findViewById: o preview infla uma árvore com ids
    // repetidos e não pode roubar a raiz desta tela.
    recentsGesture = new RecentsGesture(this, root, previewHost);
    recentsGesture.bind();
  }

  @Override
  protected void onResume() {
    super.onResume();
    // Voltar dos recentes deixa a raiz deslocada; a direção pode ter mudado
    // por um backup importado enquanto esta tela estava parada.
    recentsGesture.bind();
    recentsGesture.reset();
    // Reconstruir é o jeito mais curto de refletir o resumo novo dos gestos e
    // qualquer preferência restaurada.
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

    rows.addView(ui.toggle(getString(R.string.settings_wallpaper_title),
        getString(R.string.settings_wallpaper_summary),
        prefs.isWallpaperSolidario(),
        ligado -> {
          prefs.setWallpaperSolidario(ligado);
          // Repinta na hora: o item existe para ver o efeito.
          WallpaperHelper.aplicarSePrecisar(this);
          recreate();
        }));

    rows.addView(ui.option(getString(R.string.settings_export_title),
        getString(R.string.settings_export_summary),
        () -> exportar.launch("nothing-launcher.txt")));

    rows.addView(ui.option(getString(R.string.settings_import_title),
        getString(R.string.settings_import_summary),
        () -> importar.launch(new String[] {"text/plain", "application/octet-stream", "*/*"})));
  }

  // ------------------------------------------------------ cópia de segurança

  private void gravar(@Nullable Uri arquivo) {
    if (arquivo == null) {
      return;
    }
    try (OutputStream out = getContentResolver().openOutputStream(arquivo)) {
      if (out == null) {
        throw new IOException("sem stream");
      }
      PrefsBackup.exportTo(this, out);
      aviso(R.string.settings_export_done);
    } catch (IOException e) {
      aviso(R.string.settings_export_failed);
    }
  }

  private void ler(@Nullable Uri arquivo) {
    if (arquivo == null) {
      return;
    }
    int chaves;
    try (InputStream in = getContentResolver().openInputStream(arquivo)) {
      if (in == null) {
        throw new IOException("sem stream");
      }
      chaves = PrefsBackup.importFrom(this, in);
    } catch (IOException e) {
      aviso(R.string.settings_import_failed);
      return;
    }
    if (chaves == 0) {
      aviso(R.string.settings_import_failed);
      return;
    }
    // O wallpaper gravado é o da configuração importada, e a tela muda de cor.
    WallpaperHelper.aplicarSePrecisar(this);
    aviso(R.string.settings_import_done);
    recreate();
  }

  private void aviso(int mensagem) {
    Toast.makeText(this, mensagem, Toast.LENGTH_SHORT).show();
  }

  // -------------------------------------------------------------- rótulos

  private String gesturesSummary() {
    // O resumo é uma frase; os rótulos do diálogo é que começam com maiúscula.
    return getString(R.string.settings_gestures_summary,
        minuscula(recentsLabel(prefs.getGestureRecents())),
        minuscula(searchLabel(prefs.getGestureSearch())));
  }

  private String minuscula(String texto) {
    return texto.isEmpty()
        ? texto
        : Character.toLowerCase(texto.charAt(0)) + texto.substring(1);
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
   * Rótulos dos tamanhos de fonte, na mesma ordem de Prefs.FONT_SCALES.
   *
   * A lista é o que amarra as duas: um tamanho novo sem rótulo, ou um rótulo
   * sem tamanho, mostra um item sem nome no seletor.
   */
  private static final int[] FONT_SIZE_LABELS = {
      R.string.font_size_small,   // Mínimo
      R.string.font_size_medium,  // Pequeno
      R.string.font_size_large,   // Médio
      R.string.font_size_huge,    // Grande
      R.string.font_size_giant,   // Muito grande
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
