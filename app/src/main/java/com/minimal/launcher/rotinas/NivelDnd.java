package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How much silence a profile asks for. The order matters: when two blocks
 * overlap, the most restrictive level wins, so a veto is never cancelled by
 * another block.
 */
public enum NivelDnd {

    /** The block does not touch the phone's Do Not Disturb at all. */
    NAO_MEXER(0),
    PRIORIDADE(1),
    ALARMES(2),
    NADA(3);

    /** Bigger means more silence. */
    public final int silencio;

    NivelDnd(int silencio) {
        this.silencio = silencio;
    }

    private static final Pattern ACENTOS =
            Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    /** The level written in the text, or null when the word is not one of them. */
    @Nullable
    public static NivelDnd deTexto(@NonNull String valor) {
        switch (semAcento(valor)) {
            case "nada":
            case "nenhum":
            case "total":
                return NADA;
            case "alarmes":
            case "alarme":
                return ALARMES;
            case "prioridade":
                return PRIORIDADE;
            case "nao mexer":
            case "nao":
            case "manter":
                return NAO_MEXER;
            default:
                return null;
        }
    }

    /** The words the parser accepts, for the error message and for the hint line. */
    @NonNull
    public static String aceitos() {
        return "nada, alarmes, prioridade ou nao mexer";
    }

    @NonNull
    static String semAcento(@NonNull String valor) {
        String minusculo = valor.trim().toLowerCase(Locale.ROOT);
        return ACENTOS.matcher(Normalizer.normalize(minusculo, Normalizer.Form.NFD))
                .replaceAll("")
                .replaceAll("\\s+", " ");
    }
}
