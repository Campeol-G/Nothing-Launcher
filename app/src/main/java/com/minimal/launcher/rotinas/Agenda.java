package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the text means: the reusable blocks, the normal and pause routines, and
 * the lines that could not be read. The errors are part of the result, not an
 * exception: one bad line may not throw away the other eleven.
 */
public final class Agenda {

    private final List<Rotina> normal;
    private final List<Rotina> pausa;
    private final Map<String, Perfil> perfis;
    private final List<String> erros;

    Agenda(@NonNull Map<String, Perfil> perfis, @NonNull List<Rotina> normal,
           @NonNull List<Rotina> pausa, @NonNull List<String> erros) {
        this.normal = Collections.unmodifiableList(normal);
        this.pausa = Collections.unmodifiableList(pausa);
        this.perfis = Collections.unmodifiableMap(new LinkedHashMap<>(perfis));
        this.erros = Collections.unmodifiableList(erros);
    }

    @NonNull
    public List<Rotina> normal() {
        return normal;
    }

    @NonNull
    public List<Rotina> pausa() {
        return pausa;
    }

    @NonNull
    public Map<String, Perfil> perfisMap() {
        return perfis;
    }

    /** In the order the text defines them: the settings screen lists them that way. */
    @NonNull
    public Collection<Perfil> perfis() {
        return perfis.values();
    }

    @Nullable
    public Perfil perfil(@NonNull String nome) {
        return perfis.get(nome);
    }

    /** Every block referenced by a routine and defined in the text, in mention order. */
    @NonNull
    public Set<String> blocosUsados() {
        Set<String> usados = new LinkedHashSet<>();
        for (Rotina entrada : normal) {
            if (perfis.containsKey(entrada.perfil)) {
                usados.add(entrada.perfil);
            }
        }
        for (Rotina entrada : pausa) {
            if (perfis.containsKey(entrada.perfil)) {
                usados.add(entrada.perfil);
            }
        }
        return usados;
    }

    @NonNull
    public List<String> erros() {
        return erros;
    }

    public boolean vazia() {
        return normal.isEmpty() && pausa.isEmpty();
    }
}
