package com.minimal.launcher.rotinas;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.ThemeHelper;

/**
 * The one friction dialog: a wait and a phrase typed by hand before something
 * hard to undo happens. The wait is measured by the monotonic clock, not by
 * ticks: a phone that sleeps during the dialog still serves the full minute.
 */
public final class AtritoDialog {

    private static final long ESPERA_MS = 60_000L;
    private static final long PASSO_MS = 250L;

    private AtritoDialog() {
    }

    /**
     * Opens the dialog and runs {@code aoConfirmar} only after the countdown is
     * over and the phrase matches. Cancel, back and a dismiss run nothing.
     */
    public static void abrir(@NonNull Activity activity, @NonNull String titulo,
                             @NonNull String mensagem, @NonNull String frase,
                             @NonNull String botao, @NonNull Runnable aoConfirmar) {
        final CampoFrase campo = new CampoFrase(activity);
        campo.setHint(frase);
        campo.setFilters(new InputFilter[]{
                new InputFilter.LengthFilter(frase.length() + 32)});

        int foreground = ThemeHelper.getHomeForegroundColor(activity);
        float rowSize = activity.getResources().getDimension(R.dimen.settings_row_size);
        campo.setTypeface(FontCombo.getInterfaceFont(activity));
        campo.setTextSize(TypedValue.COMPLEX_UNIT_PX, rowSize);
        campo.setTextColor(foreground);
        campo.setHintTextColor(foreground);

        final TextView texto = new TextView(activity);
        texto.setTypeface(FontCombo.getInterfaceFont(activity));
        texto.setTextSize(TypedValue.COMPLEX_UNIT_PX, rowSize);
        texto.setTextColor(foreground);
        texto.setText(activity.getString(R.string.atrito_contagem, mensagem, 60));

        int horizontal = activity.getResources()
                .getDimensionPixelSize(R.dimen.settings_section_padding);
        int vertical = activity.getResources()
                .getDimensionPixelSize(R.dimen.rotinas_hint_padding);
        LinearLayout corpo = new LinearLayout(activity);
        corpo.setOrientation(LinearLayout.VERTICAL);
        corpo.setPadding(horizontal, vertical, horizontal, 0);
        corpo.addView(texto, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams campoParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        campoParams.setMargins(0, vertical, 0, 0);
        corpo.addView(campo, campoParams);

        final AlertDialog dialogo = new AlertDialog.Builder(activity)
                .setTitle(titulo)
                .setView(corpo)
                .setPositiveButton(botao, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialogo.show();

        final Button positivo = dialogo.getButton(AlertDialog.BUTTON_POSITIVE);
        final Handler handler = new Handler(Looper.getMainLooper());
        final long fim = SystemClock.elapsedRealtime() + ESPERA_MS;
        final boolean[] liberado = {false};

        final Runnable atualizarBotao = () -> {
            String escrito = campo.getText() == null ? "" : campo.getText().toString().trim();
            positivo.setEnabled(liberado[0] && escrito.equalsIgnoreCase(frase.trim()));
        };

        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!dialogo.isShowing()) {
                    return;
                }
                long restante = Math.max(0L, fim - SystemClock.elapsedRealtime());
                int segundos = (int) ((restante + 999L) / 1000L);
                texto.setText(activity.getString(R.string.atrito_contagem, mensagem, segundos));
                liberado[0] = restante == 0L;
                atualizarBotao.run();
                if (restante > 0L) {
                    handler.postDelayed(this, Math.min(PASSO_MS, restante));
                }
            }
        };

        final TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                atualizarBotao.run();
            }
        };

        campo.addTextChangedListener(watcher);
        positivo.setEnabled(false);
        positivo.setOnClickListener(v -> {
            if (!positivo.isEnabled()) {
                return;
            }
            dialogo.dismiss();
            aoConfirmar.run();
        });
        dialogo.setOnDismissListener(d -> {
            handler.removeCallbacks(tick);
            campo.removeTextChangedListener(watcher);
        });
        handler.post(tick);
    }
}
