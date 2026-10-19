package com.minimal.launcher.recents;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O que a tela faz com a lista de apps abertos depois que o sistema a devolveu.
 *
 * A task não muda quando o app é reaberto, então só o instante da dispensa
 * diz se a task que chegou é de antes ou de depois do X: um app dispensado e
 * reaberto sumia da lista para sempre, sem aviso.
 */
public final class RecentRanker {

    private RecentRanker() {
    }

    /**
     * A lista que a tela mostra: na ordem do sistema, sem repetido (só a task
     * mais recente de cada pacote entra) e sem o que foi dispensado depois de
     * aberto.
     *
     * @param dismissedAt pacote → instante da dispensa. Ausente = nunca.
     * @param lastActiveAt pacote → instante da última vez que a task ficou
     *                     ativa, o mesmo relógio que o sistema usa para ordenar.
     */
    @NonNull
    public static List<String> apply(@NonNull List<String> packages,
                                     @NonNull Map<String, Long> dismissedAt,
                                     @NonNull Map<String, Long> lastActiveAt) {
        Set<String> seen = new LinkedHashSet<>();
        List<String> result = new ArrayList<>(packages.size());
        for (String packageName : packages) {
            if (packageName == null || packageName.isEmpty()) {
                continue;
            }
            if (!seen.add(packageName)) {
                continue;
            }
            Long dismissed = dismissedAt.get(packageName);
            Long active = lastActiveAt.get(packageName);
            if (dismissed != null && (active == null || dismissed >= active)) {
                // A task é de antes da dispensa (ou não há instante para
                // comparar): a pessoa já mandou tirar, então o app fica fora.
                continue;
            }
            result.add(packageName);
        }
        return Collections.unmodifiableList(result);
    }
}