package com.minimal.launcher.settings;

import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.ThemeHelper;

import java.util.function.Consumer;

/**
 * As linhas e o diálogo de escolha única das duas telas de configuração. Ficam
 * iguais de propósito: a tela filha não pode parecer de outro app.
 */
final class SettingsUi {

    interface OnPicked {
        void onPicked(int index);
    }

    private final AppCompatActivity activity;

    SettingsUi(@NonNull AppCompatActivity activity) {
        this.activity = activity;
    }

    /** Linha com título e valor atual; o toque abre o seletor ou outra tela. */
    @NonNull
    View option(String title, String valueLabel, @NonNull Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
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

    /** Linha de liga e desliga: a pergunta aqui é de estado, não de escolha. */
    @NonNull
    View toggle(String title, String summary, boolean ligado,
                @NonNull Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(ripple());
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout textos = new LinearLayout(activity);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.addView(label(title, R.dimen.settings_row_size, false));
        textos.addView(label(summary, R.dimen.settings_summary_size, true));
        row.addView(textos, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch interruptor = new Switch(activity);
        interruptor.setChecked(ligado);
        interruptor.setTextColor(ThemeHelper.getHomeForegroundColor(activity));
        // O Switch é só a figura: o alvo é a linha inteira. Clicável, ele
        // consumiria o toque e ligaria sozinho, e a preferência não seria gravada.
        interruptor.setClickable(false);
        interruptor.setFocusable(false);
        row.setOnClickListener(v -> {
            interruptor.setChecked(!interruptor.isChecked());
            onChange.accept(interruptor.isChecked());
        });
        row.addView(interruptor);

        return row;
    }

    @NonNull
    TextView label(String text, int sizeRes, boolean secondary) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                activity.getResources().getDimension(sizeRes));
        // Nascem depois de ThemeHelper.paint(), que só alcança a árvore que já
        // existia: sem esta cor sumiriam sobre um combo escuro.
        view.setTextColor(ThemeHelper.getHomeForegroundColor(activity));
        view.setTypeface(FontCombo.getInterfaceFont(activity));
        if (secondary) {
            // Recuado, mas ainda legível: o valor atual é informação, não enfeite.
            view.setAlpha(0.7f);
        }
        return view;
    }

    /** selectableItemBackground é resolvido pelo tema; não existe como recurso. */
    @Nullable
    Drawable ripple() {
        TypedValue value = new TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId != 0
                ? ContextCompat.getDrawable(activity, value.resourceId)
                : null;
    }

    void chooseSingle(String title, String[] labels, int selectedIndex,
                      @NonNull OnPicked onPicked) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setSingleChoiceItems(labels, selectedIndex, (dialog, which) -> {
                    onPicked.onPicked(which);
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
