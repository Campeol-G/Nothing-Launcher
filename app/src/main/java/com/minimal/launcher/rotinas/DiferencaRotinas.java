package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Whether the pause routine changes anything: entries normalized (days, hours,
 * effective block rules) and compared as sets, so comments, order and block
 * names do not count — two names with the same rules are the same silence.
 */
public final class DiferencaRotinas {

    private DiferencaRotinas() {
    }

    public static boolean iguais(@NonNull List<Rotina> normal, @NonNull List<Rotina> pausa,
                                 @NonNull Map<String, Perfil> perfis) {
        return forma(normal, perfis).equals(forma(pausa, perfis));
    }

    @NonNull
    private static Set<String> forma(@NonNull List<Rotina> entradas,
                                     @NonNull Map<String, Perfil> perfis) {
        Set<String> forma = new TreeSet<>();
        for (Rotina entrada : entradas) {
            Perfil perfil = perfis.get(entrada.perfil);
            String regras = perfil == null ? "|" + entrada.perfil : perfil.assinatura();
            forma.add(Dias.texto(entrada.dias) + "|" + Minutos.texto(entrada.inicioMin)
                    + "-" + Minutos.texto(entrada.fimMin) + "|" + regras);
        }
        return forma;
    }
}
