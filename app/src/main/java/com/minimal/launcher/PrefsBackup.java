package com.minimal.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.rotinas.Agenda;
import com.minimal.launcher.rotinas.Ajustes;
import com.minimal.launcher.rotinas.CotaBlocos;
import com.minimal.launcher.rotinas.CotaRotinas;
import com.minimal.launcher.rotinas.DiferencaRotinas;
import com.minimal.launcher.rotinas.Pausa;
import com.minimal.launcher.rotinas.PausaRegras;
import com.minimal.launcher.rotinas.RotinaParser;
import java.time.LocalDate;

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
 * Preferences copy: one inside the app, another in a file chosen by the person.
 *
 * The internal copy is rewritten on every change and handed back on its own if
 * the preferences show up empty at startup — the case of a lost preferences
 * file. The export leaves the app and survives any device cleanup.
 */
public final class PrefsBackup {

    private static final String FILE = "prefs_backup.txt";

    private static final String ROTINAS_ATIVA = "rotinas_ativa";
    private static final String ROTINAS_RASCUNHO = "rotinas_rascunho";
    private static final String ROTINAS_RASCUNHO_EM = "rotinas_rascunho_em";
    private static final String ROTINAS_RASCUNHO_FALHOU = "rotinas_rascunho_falhou";
    private static final String ROTINAS_COTA_BLOCOS = "rotinas_cota_blocos";
    private static final String ROTINAS_COTA_ROTINAS = "rotinas_cota_rotinas";
    private static final String ROTINAS_AJUSTES = "rotinas_ajustes";
    private static final String ROTINAS_SKIP = "rotinas_skip";
    private static final String ROTINAS_AVISO_DND = "rotinas_aviso_dnd";
    private static final String ROTINAS_PAUSA_INICIO = "rotinas_pausa_inicio";
    private static final String ROTINAS_PAUSA_FIM = "rotinas_pausa_fim";
    private static final String ROTINAS_PAUSA_EXTENSOES = "rotinas_pausa_extensoes";
    private static final String ROTINAS_PAUSA_EDICOES = "rotinas_pausa_edicoes";
    private static final String ROTINAS_PAUSA_ANTERIOR_FIM = "rotinas_pausa_anterior_fim";

    /** The listener lives here: SharedPreferences only keeps a weak reference. */
    @Nullable
    private static SharedPreferences.OnSharedPreferenceChangeListener listener;

    /** During an import the mirror waits for the end, so it does not write N times. */
    private static boolean importing;

    private PrefsBackup() {
    }

    static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE);
    }

    /** Registers the mirror: the internal copy is rewritten on every change. */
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

    /** Hands the mirror's preferences back when they came up empty. */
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

    /** The preferences on a single line, for the startup log. */
    static String summary(@NonNull Context context) {
        return serialize(prefs(context).getAll()).replace('\n', ';');
    }

    // ------------------------------------------------------- internal file

    private static void save(@NonNull Context context) {
        String text = serialize(prefs(context).getAll());
        File target = new File(context.getFilesDir(), FILE);
        File temp = new File(context.getFilesDir(), FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            android.util.Log.w("PREFS", "mirror not written: " + e);
            return;
        }
        // Renaming swaps the whole file at once: a half-written mirror would be
        // worse than none.
        if (!temp.renameTo(target)) {
            android.util.Log.w("PREFS", "mirror not swapped: " + target);
        }
    }

    // ------------------------------------------------------- external export

    /** Writes the preferences to the file the person chose. */
    public static void exportTo(@NonNull Context context, @NonNull OutputStream out)
            throws IOException {
        out.write(serialize(prefs(context).getAll()).getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    /** Replaces the preferences with the file's. Returns how many keys came in. */
    public static int importFrom(@NonNull Context context, @NonNull InputStream in)
            throws IOException {
        Map<String, Object> values = parse(read(in));
        if (values.isEmpty()) {
            return 0;
        }
        Map<String, Object> preparado = prepararImportacao(values);
        if (preparado == null) {
            // An invalid schedule rejects the whole import: applying the other keys
            // while silently dropping the schedule would be worse than refusing.
            return 0;
        }
        values = preparado;
        importing = true;
        try {
            apply(prefs(context), values);
        } finally {
            importing = false;
        }
        save(context);
        return values.size();
    }

    /**
     * Cleans a backup before it touches the preferences: the schedule must parse,
     * drafts and skips belong to the phone they came from, and the quota is
     * normalized so a hand-edited file cannot break the counter.
     *
     * @return the map to apply, or null when the import must be rejected whole.
     */
    @Nullable
    static Map<String, Object> prepararImportacao(@NonNull Map<String, Object> values) {
        Map<String, Object> limpo = new HashMap<>(values);

        Object ativa = limpo.get(ROTINAS_ATIVA);
        if (ativa != null) {
            if (!(ativa instanceof String)) {
                return null;
            }
            String texto = (String) ativa;
            if (!texto.trim().isEmpty()) {
                Agenda agenda = RotinaParser.parse(texto);
                if (!agenda.erros().isEmpty()) {
                    return null;
                }
            }
        }

        // A draft would be promoted on the importing phone at the next midnight,
        // and a skip would suppress somebody else's block today.
        limpo.remove(ROTINAS_RASCUNHO);
        limpo.remove(ROTINAS_RASCUNHO_EM);
        limpo.remove(ROTINAS_RASCUNHO_FALHOU);
        limpo.remove(ROTINAS_SKIP);
        limpo.remove(ROTINAS_AVISO_DND);

        Object cota = limpo.get(ROTINAS_COTA_BLOCOS);
        if (cota instanceof String) {
            String normalizada = CotaBlocos.serializar(CotaBlocos.parse((String) cota));
            if (normalizada.isEmpty()) {
                limpo.remove(ROTINAS_COTA_BLOCOS);
            } else {
                limpo.put(ROTINAS_COTA_BLOCOS, normalizada);
            }
        } else if (cota != null) {
            // A number or boolean here is not the line format; dropping the quota is
            // safer than letting the first edit crash while counting.
            limpo.remove(ROTINAS_COTA_BLOCOS);
        }

        Object cotaRotinas = limpo.get(ROTINAS_COTA_ROTINAS);
        if (cotaRotinas instanceof String) {
            String normalizada =
                    CotaRotinas.serializar(CotaRotinas.parse((String) cotaRotinas));
            if (normalizada.isEmpty()) {
                limpo.remove(ROTINAS_COTA_ROTINAS);
            } else {
                limpo.put(ROTINAS_COTA_ROTINAS, normalizada);
            }
        } else if (cotaRotinas != null) {
            limpo.remove(ROTINAS_COTA_ROTINAS);
        }

        if (!pausaValida(limpo)) {
            return null;
        }

        // Adjustments ride along only when they can still apply: malformed lines
        // fall out in the parse, and anything expired or swallowed by the
        // imported pause falls out here. What stays is exactly what the day
        // view would show.
        Object ajustes = limpo.get(ROTINAS_AJUSTES);
        if (ajustes instanceof String) {
            Pausa pausa = Pausa.ler(
                    texto(limpo.get(ROTINAS_PAUSA_INICIO)),
                    texto(limpo.get(ROTINAS_PAUSA_FIM)),
                    inteiro(limpo.get(ROTINAS_PAUSA_EXTENSOES)),
                    inteiro(limpo.get(ROTINAS_PAUSA_EDICOES)));
            String normalizados = Ajustes.parse((String) ajustes)
                    .semInvalidos(LocalDate.now(), pausa).semConflitos().serializar();
            if (normalizados.isEmpty()) {
                limpo.remove(ROTINAS_AJUSTES);
            } else {
                limpo.put(ROTINAS_AJUSTES, normalizados);
            }
        } else if (ajustes != null) {
            limpo.remove(ROTINAS_AJUSTES);
        }

        return limpo;
    }

    /**
     * A pause rides along only as a consistent set: well-formed dates within the
     * 45-day cap and routines that actually differ. Garbage dates drop the keys
     * (like a bad quota line); a pause that changes nothing rejects the file.
     */
    private static boolean pausaValida(@NonNull Map<String, Object> limpo) {
        Object inicio = limpo.get(ROTINAS_PAUSA_INICIO);
        Object fim = limpo.get(ROTINAS_PAUSA_FIM);
        String inicioIso = inicio instanceof String ? ((String) inicio).trim() : "";
        String fimIso = fim instanceof String ? ((String) fim).trim() : "";
        if (inicioIso.isEmpty() && fimIso.isEmpty()) {
            removerPausa(limpo);
            return true;
        }
        Pausa pausa = Pausa.ler(inicioIso, fimIso,
                inteiro(limpo.get(ROTINAS_PAUSA_EXTENSOES)),
                inteiro(limpo.get(ROTINAS_PAUSA_EDICOES)));
        if (!pausa.existe()) {
            removerPausa(limpo);
            return true;
        }
        if (pausa.diasTotal() > PausaRegras.MAXIMO_DIAS) {
            return false;
        }
        Object ativa = limpo.get(ROTINAS_ATIVA);
        if (ativa instanceof String) {
            Agenda agenda = RotinaParser.parse((String) ativa);
            if (DiferencaRotinas.iguais(agenda.normal(), agenda.pausa(), agenda.perfisMap())) {
                return false;
            }
        }
        limpo.put(ROTINAS_PAUSA_INICIO, inicioIso);
        limpo.put(ROTINAS_PAUSA_FIM, fimIso);
        limpo.put(ROTINAS_PAUSA_EXTENSOES, pausa.extensoes);
        limpo.put(ROTINAS_PAUSA_EDICOES, pausa.edicoes);
        Object anterior = limpo.get(ROTINAS_PAUSA_ANTERIOR_FIM);
        if (anterior instanceof String && !((String) anterior).trim().isEmpty()
                && Pausa.ler((String) anterior, (String) anterior, 0, 0).inicio == null) {
            limpo.remove(ROTINAS_PAUSA_ANTERIOR_FIM);
        }
        return true;
    }

    private static void removerPausa(@NonNull Map<String, Object> limpo) {
        limpo.remove(ROTINAS_PAUSA_INICIO);
        limpo.remove(ROTINAS_PAUSA_FIM);
        limpo.remove(ROTINAS_PAUSA_EXTENSOES);
        limpo.remove(ROTINAS_PAUSA_EDICOES);
        limpo.remove(ROTINAS_PAUSA_ANTERIOR_FIM);
    }

    private static int inteiro(@Nullable Object valor) {
        if (valor instanceof Number) {
            return Math.max(0, ((Number) valor).intValue());
        }
        return 0;
    }

    @NonNull
    private static String texto(@Nullable Object valor) {
        return valor instanceof String ? ((String) valor).trim() : "";
    }

    // -------------------------------------------------------------- format

    /**
     * The format is one key per line: type, key and value, separated by tabs.
     * Strings are escaped, because the favorites list has a line break inside
     * it.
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
