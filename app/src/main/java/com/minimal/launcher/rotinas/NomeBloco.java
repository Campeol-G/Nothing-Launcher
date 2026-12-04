package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Set;

/**
 * The name a new block gets. The writer trusts whoever calls it: a name with a
 * line break would write a line of its own into the text, and a name the text
 * already has would rewrite that block instead of adding one. Both are refused
 * here, before anything is written.
 */
public final class NomeBloco {

    /** What is wrong with the name, when something is. */
    public enum Erro {
        /** Nothing was typed. */
        VAZIO,
        /** The name has a line break: it would become a line of its own. */
        QUEBRA,
        /** The text already has a block with this name. */
        EXISTE
    }

    private NomeBloco() {
    }

    /**
     * @param nome the name as the person typed it
     * @param existentes the block names the text already has
     * @return the problem with the name, or null when it can be used
     */
    @Nullable
    public static Erro problema(@NonNull String nome, @NonNull Set<String> existentes) {
        if (nome.indexOf('\n') >= 0 || nome.indexOf('\r') >= 0) {
            return Erro.QUEBRA;
        }
        String alvo = nome.trim();
        if (alvo.isEmpty()) {
            return Erro.VAZIO;
        }
        if (existentes.contains(alvo)) {
            return Erro.EXISTE;
        }
        return null;
    }
}
