package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Packages a routine may never hide, suspend or block: the phone must keep working. */
public final class ListaSeguranca {

    private ListaSeguranca() {
    }

    public static boolean seguro(@NonNull String pacote, @NonNull Set<String> seguros) {
        return !pacote.isEmpty() && seguros.contains(pacote);
    }

    /** The packages that are not safe, in the same order they came in. */
    @NonNull
    public static List<String> filtrar(@NonNull Collection<String> pacotes,
                                       @NonNull Set<String> seguros) {
        List<String> filtrados = new ArrayList<>(pacotes.size());
        for (String pacote : pacotes) {
            if (!seguro(pacote, seguros)) {
                filtrados.add(pacote);
            }
        }
        return filtrados;
    }
}
