package com.minimal.launcher.settings;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.ColorCombo;
import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.LauncherUtils;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.PrefsBackup;
import com.minimal.launcher.R;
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

  @Override
  protected void onCreate(@Nullable Bundle savedInstanceState) {
    ThemeHelper.applyNightMode(this);
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_settings);

    prefs = new Prefs(this);

    View root = findViewById(R.id.root);
    ThemeHelper.applyInsets(this, root, 26, 30, 18);
    ThemeHelper.applySystemBars(this);
    ThemeHelper.paint(this, root, false);

    // Mesmo arrasto das outras telas: quem aplica o gesto é a tela de destino.
    LauncherUtils.bindRecentAppsGesture((EdgeGestureLayout) root);

    TextView title = findViewById(R.id.settings_title);
    title.setTypeface(FontCombo.getTitleFont(this));
    title.setTextSize(TypedValue.COMPLEX_UNIT_PX,
        getResources().getDimension(R.dimen.settings_title_size));

    buildRows(findViewById(R.id.settings_rows));
  }

  private void buildRows(@NonNull LinearLayout rows) {
    rows.addView(option(getString(R.string.settings_color_combo_title),
        colorComboLabel(prefs.getColorCombo()),
        () -> chooseSingle(
            getString(R.string.settings_color_combo_title),
            colorComboLabels(),
            prefs.getColorCombo(),
            value -> {
              prefs.setColorCombo(value);
              recreate();
            })));

    rows.addView(option(getString(R.string.settings_font_combo_title),
        fontComboLabel(prefs.getFontCombo()),
        () -> chooseSingle(
            getString(R.string.settings_font_combo_title),
            fontComboLabels(),
            prefs.getFontCombo(),
            value -> {
              prefs.setFontCombo(value);
              recreate();
            })));

        rows.addView(option(getString(R.string.settings_dominant_hand_title),
                handLabel(prefs.getDominantHand()),
                () -> chooseSingle(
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

        rows.addView(option(getString(R.string.settings_clock_format_title),
                Prefs.CLOCK_STACKED.equals(prefs.getClockFormat())
                        ? getString(R.string.clock_format_stacked)
                        : getString(R.string.clock_format_line),
                () -> chooseSingle(
                        getString(R.string.settings_clock_format_title),
                        new String[]{getString(R.string.clock_format_stacked),
                                getString(R.string.clock_format_line)},
                        Prefs.CLOCK_STACKED.equals(prefs.getClockFormat()) ? 0 : 1,
                        index -> {
                            prefs.setClockFormat(index == 0
                                    ? Prefs.CLOCK_STACKED : Prefs.CLOCK_LINE);
                            recreate();
                        })));

        rows.addView(option(getString(R.string.settings_date_format_title),
                Prefs.DATE_NUMERIC.equals(prefs.getDateFormat())
                        ? getString(R.string.date_format_numeric)
                        : getString(R.string.date_format_extended),
                () -> chooseSingle(
                        getString(R.string.settings_date_format_title),
                        new String[]{getString(R.string.date_format_extended),
                                getString(R.string.date_format_numeric)},
                        Prefs.DATE_NUMERIC.equals(prefs.getDateFormat()) ? 1 : 0,
                        index -> {
                            prefs.setDateFormat(index == 1
                                    ? Prefs.DATE_NUMERIC : Prefs.DATE_EXTENDED);
                            recreate();
                        })));


    rows.addView(option(getString(R.string.settings_font_size_title),
        fontSizeLabel(prefs.getFontScale()),
        () -> {
          String[] labels = new String[Prefs.FONT_SCALES.length];
          String[] keys = new String[Prefs.FONT_SCALES.length];
          for (int index = 0; index < Prefs.FONT_SCALES.length; index++) {
            labels[index] = fontSizeLabel(Prefs.FONT_SCALES[index]);
            keys[index] = String.valueOf(Prefs.FONT_SCALES[index]);
          }
          chooseSingle(getString(R.string.settings_font_size_title), labels,
              closestFontScaleIndex(prefs.getFontScale()),
              index -> {
                prefs.setFontScale(Float.parseFloat(keys[index]));
                recreate();
              });
        }));

    rows.addView(toggle(getString(R.string.settings_wallpaper_title),
        getString(R.string.settings_wallpaper_summary),
        prefs.isWallpaperSolidario(),
        ligado -> {
          prefs.setWallpaperSolidario(ligado);
          // Repinta na hora: o item existe para ver o efeito.
          WallpaperHelper.aplicarSePrecisar(this);
          recreate();
        }));

    rows.addView(option(getString(R.string.settings_export_title),
        getString(R.string.settings_export_summary),
        () -> exportar.launch("nothing-launcher.txt")));

    rows.addView(option(getString(R.string.settings_import_title),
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

  /**
   * Linha de liga e desliga: a pergunta aqui é de estado, não de escolha.
   */
  private View toggle(String title, String summary, boolean ligado,
      @NonNull java.util.function.Consumer<Boolean> onChange) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setBackground(ripple());
    row.setClickable(true);
    row.setFocusable(true);

    LinearLayout textos = new LinearLayout(this);
    textos.setOrientation(LinearLayout.VERTICAL);
    textos.addView(label(title, R.dimen.settings_row_size, false));
    textos.addView(label(summary, R.dimen.settings_summary_size, true));
    row.addView(textos, new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    android.widget.Switch interruptor = new android.widget.Switch(this);
    interruptor.setChecked(ligado);
    interruptor.setTextColor(ThemeHelper.getHomeForegroundColor(this));
    // O Switch é só a figura: o alvo é a linha inteira. Clicável, ele consumiria
    // o toque e ligaria sozinho, e a preferência não seria gravada.
    interruptor.setClickable(false);
    interruptor.setFocusable(false);
    row.setOnClickListener(v -> {
      interruptor.setChecked(!interruptor.isChecked());
      onChange.accept(interruptor.isChecked());
    });
    row.addView(interruptor);

    return row;
  }

  // ---------------------------------------------------------- construção

  private View option(String title, String valueLabel, @NonNull Runnable onClick) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setGravity(Gravity.START);
    row.setBackground(ripple());
    row.setClickable(true);
    row.setFocusable(true);

    row.addView(label(title, R.dimen.settings_row_size, false));

    TextView value = label(valueLabel, R.dimen.settings_summary_size, true);
    row.addView(value, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    row.setOnClickListener(v -> onClick.run());
    return row;
  }

    private TextView label(String text, int sizeRes, boolean secondary) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(sizeRes));
        // Nascem depois de ThemeHelper.paint(), que só alcança a árvore que já
        // existia: sem esta cor sumiriam sobre um combo escuro.
        view.setTextColor(ThemeHelper.getHomeForegroundColor(this));
        view.setTypeface(FontCombo.getInterfaceFont(this));
        if (secondary) {
            // Recuado, mas ainda legível: o valor atual é informação, não enfeite.
            view.setAlpha(0.7f);
        }
        return view;
    }

  /** selectableItemBackground é resolvido pelo tema; não existe como recurso. */
  @Nullable
  private android.graphics.drawable.Drawable ripple() {
    TypedValue value = new TypedValue();
    getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
    return value.resourceId != 0
        ? androidx.core.content.ContextCompat.getDrawable(this, value.resourceId)
        : null;
  }

  // -------------------------------------------------------------- diálogo

  private interface OnPicked {
    void onPicked(int index);
  }

  private void chooseSingle(String title, String[] labels, int selectedIndex,
      @NonNull OnPicked onPicked) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setSingleChoiceItems(labels, selectedIndex, (dialog, which) -> {
          onPicked.onPicked(which);
          dialog.dismiss();
        })
        .setNegativeButton(R.string.action_cancel, null)
        .show();
  }

  // -------------------------------------------------------------- rótulos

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
