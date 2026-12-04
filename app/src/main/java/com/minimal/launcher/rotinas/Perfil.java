package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a block does: the Do Not Disturb level, the apps it frees and the apps it
 * hides. The names are kept as written — resolving them into installed packages
 * is the Android side's job, and the parser has no Context to do it with.
 */
public final class Perfil {

    @NonNull
    public final String nome;
    @NonNull
    public final NivelDnd dnd;
    /** Apps the block allows. Non-empty means everything else is hidden. */
    @NonNull
    public final List<String> libera;
    /** Apps the block hides, on top of whatever the allow list already hides. */
    @NonNull
    public final List<String> esconde;

    public Perfil(@NonNull String nome, @NonNull NivelDnd dnd,
                  @NonNull List<String> libera, @NonNull List<String> esconde) {
        this.nome = nome;
        this.dnd = dnd;
        this.libera = Collections.unmodifiableList(libera);
        this.esconde = Collections.unmodifiableList(esconde);
    }

    public boolean temAllowList() {
        return !libera.isEmpty();
    }

    /** True when the block does nothing: no silence, no allow list, no hidden app. */
    public boolean vazio() {
        return dnd == NivelDnd.NAO_MEXER && libera.isEmpty() && esconde.isEmpty();
    }

    /**
     * Semantic identity, used by the planned pause to tell whether its routine is
     * different from the normal one. Names are compared without case, accents or
     * surrounding spaces, and order does not count.
     */
    @NonNull
    public String assinatura() {
        return dnd.name() + "|" + nomes(libera) + "|" + nomes(esconde);
    }

    @NonNull
    private static String nomes(@NonNull List<String> origem) {
        Set<String> limpos = new TreeSet<>();
        for (String nome : origem) {
            String limpo = NivelDnd.semAcento(nome);
            if (!limpo.isEmpty()) {
                limpos.add(limpo);
            }
        }
        return String.join(",", limpos);
    }
}
