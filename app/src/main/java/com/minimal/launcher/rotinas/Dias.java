package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The day set of an entry: Portuguese tokens in, canonical text out. An empty
 * set means every day, so the text can omit the days when the routine is daily.
 */
public final class Dias {

    @NonNull
    public static final Set<DayOfWeek> TODOS = Collections.unmodifiableSet(
            EnumSet.allOf(DayOfWeek.class));

    private static final Map<String, DayOfWeek> TOKENS = new LinkedHashMap<>();
    private static final Map<DayOfWeek, String> NOMES = new LinkedHashMap<>();

    static {
        TOKENS.put("seg", DayOfWeek.MONDAY);
        TOKENS.put("ter", DayOfWeek.TUESDAY);
        TOKENS.put("qua", DayOfWeek.WEDNESDAY);
        TOKENS.put("qui", DayOfWeek.THURSDAY);
        TOKENS.put("sex", DayOfWeek.FRIDAY);
        TOKENS.put("sab", DayOfWeek.SATURDAY);
        TOKENS.put("dom", DayOfWeek.SUNDAY);
        for (Map.Entry<String, DayOfWeek> entrada : TOKENS.entrySet()) {
            NOMES.put(entrada.getValue(), entrada.getKey());
        }
    }

    private Dias() {
    }

    /** The days written in the text, or null when any token is not a day. */
    @Nullable
    public static Set<DayOfWeek> deTexto(@NonNull String texto) {
        String limpo = NivelDnd.semAcento(texto);
        if (limpo.isEmpty()) {
            return EnumSet.allOf(DayOfWeek.class);
        }
        EnumSet<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        for (String parte : limpo.split(",", -1)) {
            String token = parte.trim();
            if (token.isEmpty()) {
                return null;
            }
            int traco = token.indexOf('-');
            if (traco < 0) {
                DayOfWeek dia = TOKENS.get(token);
                if (dia == null) {
                    return null;
                }
                dias.add(dia);
                continue;
            }
            String inicio = token.substring(0, traco).trim();
            String fim = token.substring(traco + 1).trim();
            DayOfWeek primeiro = TOKENS.get(inicio);
            DayOfWeek ultimo = TOKENS.get(fim);
            if (primeiro == null || ultimo == null || primeiro.getValue() > ultimo.getValue()) {
                return null;
            }
            dias.addAll(EnumSet.range(primeiro, ultimo));
        }
        return dias;
    }

    /** The canonical text: contiguous runs as ranges, all days as an empty text. */
    @NonNull
    public static String texto(@NonNull Set<DayOfWeek> dias) {
        if (dias.isEmpty() || dias.containsAll(TODOS)) {
            return "";
        }
        DayOfWeek[] ordem = DayOfWeek.values();
        List<String> partes = new ArrayList<>();
        int i = 0;
        while (i < ordem.length) {
            DayOfWeek dia = ordem[i];
            if (!dias.contains(dia)) {
                i++;
                continue;
            }
            int j = i;
            while (j + 1 < ordem.length && dias.contains(ordem[j + 1])) {
                j++;
            }
            partes.add(j == i ? NOMES.get(dia) : NOMES.get(dia) + "-" + NOMES.get(ordem[j]));
            i = j + 1;
        }
        return String.join(",", partes);
    }
}
