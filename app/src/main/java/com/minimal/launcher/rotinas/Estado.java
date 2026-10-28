package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What is true right now: which entries are on, what they ask for, and when the
 * next change happens. It is an answer, not a state machine — recomputing it is
 * cheap and there is no way to fall out of sync with the schedule.
 */
public final class Estado {

    /** The entries covering this instant, in the order the text defines them. */
    @NonNull
    public final List<Ativa> ativas;
    /** The most restrictive level among the active profiles. */
    @NonNull
    public final NivelDnd dnd;
    public final boolean temAllowList;
    /** Names, as written in the text; turning them into packages is the app's job. */
    @NonNull
    public final Set<String> nomesLiberados;
    @NonNull
    public final Set<String> nomesEscondidos;
    /** When the schedule changes next; null when nothing changes anymore. */
    @Nullable
    public final Fronteira proxima;
    /** Identity of this combination of blocks, so a change can be noticed. */
    @NonNull
    public final String chave;
    /** The occurrence was skipped: the text still counts, but nothing is applied. */
    public final boolean pulado;
    /** The profile to show on the home screen, or null when no block is on. */
    @Nullable
    public final String perfilPrincipal;

    private Estado(@NonNull List<Ativa> ativas, @NonNull List<Perfil> perfis,
                   @NonNull NivelDnd dnd, @NonNull Set<String> nomesLiberados,
                   @NonNull Set<String> nomesEscondidos, @Nullable Fronteira proxima,
                   @NonNull String chave, boolean pulado, @Nullable String perfilPrincipal) {
        this.ativas = Collections.unmodifiableList(ativas);
        this.dnd = dnd;
        this.temAllowList = !nomesLiberados.isEmpty();
        this.nomesLiberados = Collections.unmodifiableSet(nomesLiberados);
        this.nomesEscondidos = Collections.unmodifiableSet(nomesEscondidos);
        this.proxima = proxima;
        this.chave = chave;
        this.pulado = pulado;
        this.perfilPrincipal = perfilPrincipal;
    }

    /** Resolves the profiles of the active entries into one answer. */
    @NonNull
    public static Estado de(@NonNull List<Ativa> ativas, @NonNull Map<String, Perfil> perfis,
                            boolean pulado, @Nullable Fronteira proxima) {
        List<Perfil> ativos = new ArrayList<>(ativas.size());
        Set<String> nomes = new HashSet<>();
        Set<String> liberados = new LinkedHashSet<>();
        Set<String> escondidos = new LinkedHashSet<>();
        NivelDnd dnd = NivelDnd.NAO_MEXER;
        Ativa principal = null;

        for (Ativa ativa : ativas) {
            Perfil perfil = perfis.get(ativa.rotina.perfil);
            if (perfil == null) {
                continue;
            }
            if (nomes.add(perfil.nome)) {
                ativos.add(perfil);
            }
            liberados.addAll(perfil.libera);
            escondidos.addAll(perfil.esconde);
            // The most restrictive block wins: overlapping blocks add up, and one
            // never cancels another's veto.
            if (perfil.dnd.silencio > dnd.silencio) {
                dnd = perfil.dnd;
            }
            if (principal == null || ativa.inicio().isBefore(principal.inicio())) {
                principal = ativa;
            }
        }

        List<String> chaves = new ArrayList<>(ativas.size());
        for (Ativa ativa : ativas) {
            chaves.add(ativa.chave());
        }
        Collections.sort(chaves);

        return new Estado(ativas, ativos, dnd, liberados, escondidos, proxima,
                String.join(";", chaves), pulado,
                principal == null ? null : principal.rotina.perfil);
    }

    /** An agenda with nothing on: no silence and no restriction. */
    @NonNull
    public static Estado vazio() {
        return de(Collections.emptyList(), Collections.emptyMap(), false, null);
    }

    public boolean ativo() {
        return !pulado && !ativas.isEmpty();
    }

    /** When the schedule changes: the full instant, and its hour for the home line. */
    public static final class Fronteira {
        @NonNull
        public final LocalDateTime quando;
        @NonNull
        public final LocalTime hora;

        public Fronteira(@NonNull LocalDateTime quando, @NonNull LocalDate referencia) {
            this.quando = quando;
            this.hora = quando.toLocalTime();
        }
    }
}
