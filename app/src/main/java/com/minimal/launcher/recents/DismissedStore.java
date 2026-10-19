package com.minimal.launcher.recents;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.Prefs;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Quais apps a pessoa mandou tirar da tela, e quando.
 *
 * A task não muda quando o app é reaberto, então o instante da dispensa é o
 * único jeito de dizer "a task é de antes do X" de "a pessoa reabriu depois".
 */
public final class DismissedStore {

    private static final String KEY_DISMISSED = "dismissed_apps";
    private static final String SEPARATOR = "\n";

    private static final String FIELD_SEPARATOR = "=";

    private final SharedPreferences prefs;
    /** Pacote → instante da dispensa. O instante é o que faz o app voltar. */
    private final Map<String, Long> dismissed = new LinkedHashMap<>();

    public DismissedStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE);
        this.dismissed.putAll(parse(prefs.getString(KEY_DISMISSED, null)));
    }

    /** Cópia do estado atual, para quem chama iterar à vontade. */
    @NonNull
    public Map<String, Long> snapshot() {
        return new LinkedHashMap<>(dismissed);
    }

    public void dismiss(@NonNull String packageName, long atMillis) {
        dismissed.put(packageName, atMillis);
        persist();
    }

    /** Esquece tudo: o "limpar tudo" e o contrafluxo do app dispensado. */
    public void clear() {
        if (dismissed.isEmpty()) {
            return;
        }
        dismissed.clear();
        persist();
    }

    private void persist() {
        StringBuilder joined = new StringBuilder();
        for (Map.Entry<String, Long> entry : dismissed.entrySet()) {
            if (joined.length() > 0) {
                joined.append(SEPARATOR);
            }
            joined.append(entry.getKey()).append(FIELD_SEPARATOR).append(entry.getValue());
        }
        prefs.edit().putString(KEY_DISMISSED, joined.toString()).apply();
    }

    /**
     * Entrada malformada é ignorada: o valor vem de um arquivo que o usuário
     * pode ter editado, ou de uma versão anterior do app.
     */
    @NonNull
    private static Map<String, Long> parse(@Nullable String joined) {
        Map<String, Long> result = new LinkedHashMap<>();
        if (joined == null || joined.isEmpty()) {
            return result;
        }
        for (String line : joined.split(SEPARATOR, -1)) {
            int split = line.lastIndexOf(FIELD_SEPARATOR);
            if (split <= 0 || split == line.length() - 1) {
                continue;
            }
            try {
                result.put(line.substring(0, split),
                        Long.parseLong(line.substring(split + 1)));
            } catch (NumberFormatException ignored) {
                // Linha ilegível: a dispensa se perde e o app volta a aparecer.
            }
        }
        return result;
    }
}