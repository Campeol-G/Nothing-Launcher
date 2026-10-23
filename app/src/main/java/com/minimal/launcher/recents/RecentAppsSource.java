package com.minimal.launcher.recents;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/**
 * Os apps abertos agora, vindos do sistema.
 *
 * Não existe API pública para ler a lista de tasks, então a leitura passa
 * pelo Shizuku, que roda `dumpsys activity recents` com a identidade do
 * shell. Sem Shizuku a tela diz que não tem o que mostrar, em vez de fingir
 * lista vazia.
 */
public final class RecentAppsSource {

    /** O que a tela recebe de volta, sempre na main thread. */
    public interface Callback {
        /**
         * @param entries apps na ordem de uso, mais recente primeiro.
         * @param shizukuMissing true quando não deu para ler a lista de tasks.
         *                "Vazia" e "não deu para saber" são coisas diferentes.
         */
        void onLoaded(@NonNull List<AppEntry> entries, boolean shizukuMissing);
    }

    /** Lê a saída de `dumpsys activity recents`. Existe para permitir teste. */
    public interface TaskLister {
        /** @return a saída bruta do comando, ou null se não deu para ler. */
        String readTasks();
    }

    private RecentAppsSource() {
    }

    /**
     * Último resultado conhecido. O preview dos recentes nasce antes de a
     * leitura nova terminar; sem isto ele entraria vazio e a lista apareceria
     * depois da troca de tela.
     *
     * A escrita é sempre na main thread (o callback do loadAsync), então não
     * precisa de sincronização.
     */
    @NonNull
    private static List<AppEntry> cachedEntries = Collections.emptyList();
    private static boolean cachedShizukuMissing;
    private static boolean cachedLoaded;

    /** Cópia da última lista; nunca devolve a lista interna. */
    @NonNull
    public static List<AppEntry> cachedEntries() {
        return new ArrayList<>(cachedEntries);
    }

    /** true quando a última leitura falhou por falta de Shizuku. */
    public static boolean cachedShizukuMissing() {
        return cachedLoaded && cachedShizukuMissing;
    }

    public static void removeFromCache(@NonNull String packageName) {
        List<AppEntry> next = new ArrayList<>(cachedEntries.size());
        for (AppEntry entry : cachedEntries) {
            if (!entry.packageName.equals(packageName)) {
                next.add(entry);
            }
        }
        cachedEntries = next;
    }

    public static void clearCache() {
        cachedEntries = Collections.emptyList();
    }

    public static void loadAsync(@NonNull Context context, @NonNull Callback callback) {
        Context appContext = context.getApplicationContext();
        // O preview e a tela real mostram a mesma lista desde o primeiro
        // quadro; a leitura nova chega depois e atualiza as duas.
        if (cachedLoaded) {
            callback.onLoaded(cachedEntries(), cachedShizukuMissing);
        }
        // O resultado atravessa os dois pelo holder, porque a assinatura não
        // leva dado de um Runnable para o outro.
        final Result[] holder = new Result[1];
        AppRepository.get(appContext).executeAsync(
                () -> holder[0] = read(appContext),
                () -> {
                    Result result = holder[0];
                    if (result == null) {
                        // A fila falhou antes de read() devolver: sem isto a
                        // tela ficaria sem lista e sem nenhuma explicação.
                        cachedEntries = Collections.emptyList();
                        cachedShizukuMissing = true;
                        cachedLoaded = true;
                        callback.onLoaded(Collections.emptyList(), true);
                        return;
                    }
                    cachedEntries = new ArrayList<>(result.entries);
                    cachedShizukuMissing = result.shizukuMissing;
                    cachedLoaded = true;
                    callback.onLoaded(result.entries, result.shizukuMissing);
                });
    }

    private static final class Result {
        final List<AppEntry> entries;
        final boolean shizukuMissing;

        Result(List<AppEntry> entries, boolean shizukuMissing) {
            this.entries = entries;
            this.shizukuMissing = shizukuMissing;
        }
    }

    /**
     * Lê, interpreta e cruza. Tudo na fila: foi na main thread que a busca
     * travou na primeira tecla.
     */
    @NonNull
    private static Result read(@NonNull Context context) {
        String output;
        try {
            output = new ShizukuTaskLister().readTasks();
        } catch (RuntimeException e) {
            // Binder morto, Shizuku parado, ROM sem o comando: estado esperado.
            return new Result(Collections.emptyList(), true);
        }
        if (output == null) {
            return new Result(Collections.emptyList(), true);
        }
        return new Result(crossWithInstalledApps(context, output), false);
    }

    /**
     * Pacotes das tasks → apps de verdade, com o rótulo do Android: o
     * `dumpsys` devolve o pacote, e sem este cruzamento a linha não teria
     * nome nem o componente que a abre.
     */
    @NonNull
    private static List<AppEntry> crossWithInstalledApps(@NonNull Context context,
                                                         @NonNull String dumpsysOutput) {
        TaskListParser.Tasks tasks = TaskListParser.recentTasks(dumpsysOutput);
        List<String> packages = RecentRanker.apply(
                tasks.packages,
                new DismissedStore(context).snapshot(),
                tasks.lastActiveAt);

        HashMap<String, AppEntry> byPackage = new HashMap<>();
        for (AppEntry installed : AppRepository.get(context).getAllApps()) {
            // putIfAbsent: a lista de apps vem ordenada por rótulo, pacote e
            // componente, e "último vence" deixaria o componente de nome maior.
            byPackage.putIfAbsent(installed.packageName, installed);
        }

        List<AppEntry> result = new ArrayList<>(packages.size());
        for (String packageName : packages) {
            AppEntry installed = byPackage.get(packageName);
            if (installed != null) {
                result.add(installed);
            }
        }
        return result;
    }
}