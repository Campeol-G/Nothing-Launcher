package com.minimal.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Cópia das preferências: uma dentro do app, outra num arquivo escolhido pela
 * pessoa.
 *
 * A cópia interna é reescrita a cada mudança e devolvida sozinha se as
 * preferências aparecerem vazias na largada — o caso de um arquivo de
 * preferências perdido. A exportação sai do app, e sobrevive a qualquer
 * limpeza do aparelho.
 */
public final class PrefsBackup {

    private static final String FILE = "prefs_backup.txt";

    /** O listener vive aqui: o SharedPreferences só guarda referência fraca. */
    @Nullable
    private static SharedPreferences.OnSharedPreferenceChangeListener listener;

    /** Durante a importação o espelho espera o fim, para não escrever N vezes. */
    private static boolean importing;

    private PrefsBackup() {
    }

    static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE);
    }

    /** Registra o espelho: a cópia interna é reescrita a cada mudança. */
    static void watch(@NonNull Context context) {
        if (listener != null) {
            return;
        }
        Context app = context.getApplicationContext();
        listener = (shared, key) -> {
            if (!importing) {
                save(app);
            }
        };
        prefs(app).registerOnSharedPreferenceChangeListener(listener);
        save(app);
    }

    /** Devolve as preferências do espelho quando elas vieram vazias. */
    static boolean restoreIfEmpty(@NonNull Context context) {
        SharedPreferences prefs = prefs(context);
        if (!prefs.getAll().isEmpty()) {
            return false;
        }
        File file = new File(context.getFilesDir(), FILE);
        if (!file.exists()) {
            return false;
        }
        Map<String, Object> values = parse(read(file));
        if (values.isEmpty()) {
            return false;
        }
        apply(prefs, values);
        return true;
    }

    /** As preferências em uma linha, para o log da largada. */
    static String resumo(@NonNull Context context) {
        return serialize(prefs(context).getAll()).replace('\n', ';');
    }

    // ------------------------------------------------------- arquivo interno

    private static void save(@NonNull Context context) {
        String text = serialize(prefs(context).getAll());
        File target = new File(context.getFilesDir(), FILE);
        File temp = new File(context.getFilesDir(), FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            android.util.Log.w("PREFS", "espelho nao gravado: " + e);
            return;
        }
        // Renomear troca o arquivo inteiro de uma vez: um espelho pela metade
        // seria pior do que nenhum.
        if (!temp.renameTo(target)) {
            android.util.Log.w("PREFS", "espelho nao trocado: " + target);
        }
    }

    // ------------------------------------------------------ exportação externa

    /** Escreve as preferências no arquivo que a pessoa escolheu. */
    public static void exportTo(@NonNull Context context, @NonNull OutputStream out)
            throws IOException {
        out.write(serialize(prefs(context).getAll()).getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    /** Troca as preferências pelas do arquivo. Devolve quantas chaves entraram. */
    public static int importFrom(@NonNull Context context, @NonNull InputStream in)
            throws IOException {
        Map<String, Object> values = parse(read(in));
        if (values.isEmpty()) {
            return 0;
        }
        importing = true;
        try {
            apply(prefs(context), values);
        } finally {
            importing = false;
        }
        save(context);
        return values.size();
    }

    // ------------------------------------------------------------- formato

    /**
     * O formato é uma chave por linha: tipo, chave e valor, separados por tab.
     * As strings são escapadas, porque a lista de favoritos tem quebra de
     * linha dentro dela.
     */
    @NonNull
    static String serialize(@NonNull Map<String, ?> values) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            String type = typeOf(entry.getValue());
            if (type == null) {
                continue;
            }
            Object value = entry.getValue();
            String text = "s".equals(type) ? escape((String) value) : String.valueOf(value);
            out.append(type).append('\t').append(entry.getKey()).append('\t').append(text).append('\n');
        }
        return out.toString();
    }

    @NonNull
    static Map<String, Object> parse(@Nullable String text) {
        Map<String, Object> values = new HashMap<>();
        if (text == null) {
            return values;
        }
        for (String line : text.split("\n")) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int first = line.indexOf('\t');
            int second = first < 0 ? -1 : line.indexOf('\t', first + 1);
            if (second < 0) {
                continue;
            }
            String type = line.substring(0, first);
            String key = line.substring(first + 1, second);
            Object value = valueOf(type, line.substring(second + 1));
            if (value != null && !key.isEmpty()) {
                values.put(key, value);
            }
        }
        return values;
    }

    @Nullable
    private static String typeOf(@Nullable Object value) {
        if (value instanceof String) {
            return "s";
        }
        if (value instanceof Integer) {
            return "i";
        }
        if (value instanceof Float) {
            return "f";
        }
        if (value instanceof Boolean) {
            return "b";
        }
        if (value instanceof Long) {
            return "l";
        }
        return null;
    }

    @Nullable
    private static Object valueOf(String type, String raw) {
        try {
            switch (type) {
                case "s":
                    return unescape(raw);
                case "i":
                    return Integer.parseInt(raw);
                case "f":
                    return Float.parseFloat(raw);
                case "b":
                    return Boolean.parseBoolean(raw);
                case "l":
                    return Long.parseLong(raw);
                default:
                    return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String escape(@NonNull String value) {
        return value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    @NonNull
    private static String unescape(@NonNull String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 't') {
                    out.append('\t');
                } else if (next == 'n') {
                    out.append('\n');
                } else {
                    out.append(next);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static void apply(@NonNull SharedPreferences prefs,
            @NonNull Map<String, Object> values) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.clear();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String) {
                editor.putString(entry.getKey(), (String) value);
            } else if (value instanceof Integer) {
                editor.putInt(entry.getKey(), (Integer) value);
            } else if (value instanceof Float) {
                editor.putFloat(entry.getKey(), (Float) value);
            } else if (value instanceof Boolean) {
                editor.putBoolean(entry.getKey(), (Boolean) value);
            } else if (value instanceof Long) {
                editor.putLong(entry.getKey(), (Long) value);
            }
        }
        editor.commit();
    }

    private static String read(@NonNull File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            return read(in);
        } catch (IOException e) {
            return "";
        }
    }

    @NonNull
    private static String read(@NonNull InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
