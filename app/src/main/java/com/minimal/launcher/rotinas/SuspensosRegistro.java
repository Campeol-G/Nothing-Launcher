package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One app this launcher suspended, and when. The timestamp is not used for
 * scheduling; it is the evidence that survives a crash between the record and
 * the system call, so a stuck app can be found and freed later.
 */
public final class SuspensosRegistro {

    private static final String SEPARADOR = "|";

    @NonNull
    public final String pacote;
    public final long quando;

    public SuspensosRegistro(@NonNull String pacote, long quando) {
        this.pacote = pacote;
        this.quando = quando;
    }

    /**
     * Reads the file format, one `package|timestamp` per line. A malformed line
     * is skipped, not fatal: losing one app from the list is better than losing
     * the whole list to a truncated write.
     */
    @NonNull
    public static List<SuspensosRegistro> parse(@Nullable String texto) {
        List<SuspensosRegistro> registros = new ArrayList<>();
        if (texto == null || texto.isEmpty()) {
            return registros;
        }
        // LinkedHashMap keeps the first position of a duplicated package while
        // replacing its timestamp, so an update does not reorder the file.
        Map<String, Long> unicos = new LinkedHashMap<>();
        for (String linha : texto.split("\n")) {
            if (linha.trim().isEmpty()) {
                continue;
            }
            int separador = linha.lastIndexOf(SEPARADOR);
            if (separador <= 0 || separador == linha.length() - 1) {
                continue;
            }
            String pacote = linha.substring(0, separador);
            if (pacote.trim().isEmpty()) {
                continue;
            }
            try {
                unicos.put(pacote, Long.parseLong(linha.substring(separador + 1).trim()));
            } catch (NumberFormatException ignorada) {
                // A timestamp that is not a number makes the line useless.
            }
        }
        for (Map.Entry<String, Long> entrada : unicos.entrySet()) {
            registros.add(new SuspensosRegistro(entrada.getKey(), entrada.getValue()));
        }
        return registros;
    }

    /** The file format; an empty list is an empty text, not a lone newline. */
    @NonNull
    public static String serializar(@NonNull List<SuspensosRegistro> registros) {
        StringBuilder texto = new StringBuilder();
        for (SuspensosRegistro registro : registros) {
            texto.append(registro.pacote).append(SEPARADOR)
                    .append(registro.quando).append('\n');
        }
        return texto.toString();
    }
}
