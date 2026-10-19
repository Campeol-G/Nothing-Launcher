package com.minimal.launcher.recents;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A lista de apps abertos agora, tirada de `dumpsys activity recents`.
 *
 * Não há API pública para as tasks: o Shizuku roda o comando com a identidade
 * do shell e devolve o texto, e o preço é depender do formato de uma saída
 * humana — daí a classe ser pura e devolver vazio em vez de estourar.
 *
 * Cada bloco é um `* Recent #n: Task{...}`, com o componente da activity
 * dentro; a ordem dos blocos já vai do app mais recente ao mais antigo.
 */
final class TaskListParser {

    /** O que o sistema chama de task que não é app aberto: o launcher e os recents. */
    private static final Set<String> NON_APP_TASK_TYPES = Set.of("home", "recents");

    private static final String BLOCK_PREFIX = "* Recent #";
    /** Launcher de qualquer papel: não é app que a pessoa abriu. */
    private static final String OUR_PACKAGE = "com.minimal.launcher";
    private static final String TYPE_KEY = "type=";
    private static final String COMPONENT_KEY = "mActivityComponent=";
    private static final String COMPONENT_FALLBACK_KEY = "cmp=";
    private static final String LAST_ACTIVE_KEY = "lastActiveTime=";

    /**
     * Quantas activities a task tem. Zero = task fantasma de app encerrado:
     * o `sz` é o último campo da linha e a linha fecha com uma chave, então o
     * valor precisa perder a chave antes de virar número, senão `"0}"` passa.
     */
    private static final String SIZE_KEY = "sz=";

    private TaskListParser() {
    }

    /**
     * Pacotes dos apps abertos, do mais recente para o mais antigo, um por app.
     * `type=home` e `type=recents` saem fora, e o launcher sai pelo pacote
     * (ele abre task `type=standard` como qualquer outro).
     *
     * @return lista imutável, vazia se o formato não for reconhecido
     */
    @NonNull
    static List<String> launchablePackages(@Nullable String dumpsysOutput) {
        return recentTasks(dumpsysOutput).packages;
    }

    /** Uma task do sistema: o pacote e quando ele ficou ativo por último. */
    static final class Task {
        final String packageName;
        final long lastActiveTime;

        Task(@NonNull String packageName, long lastActiveTime) {
            this.packageName = packageName;
            this.lastActiveTime = lastActiveTime;
        }
    }

    /** O que o parser devolve: a lista na ordem do sistema, e o instante de cada uma. */
    static final class Tasks {
        final List<String> packages;
        final Map<String, Long> lastActiveAt;

        Tasks(@NonNull List<String> packages, @NonNull Map<String, Long> lastActiveAt) {
            this.packages = Collections.unmodifiableList(packages);
            this.lastActiveAt = Collections.unmodifiableMap(lastActiveAt);
        }
    }

    /**
     * As tasks do sistema, com o instante de cada uma. O instante é o
     * `lastActiveTime` do dumpsys, e é ele que diz à tela se uma dispensa ainda
     * vale: a task é a mesma antes e depois de o app ser reaberto.
     */
    @NonNull
    static Tasks recentTasks(@Nullable String dumpsysOutput) {
        if (dumpsysOutput == null || dumpsysOutput.isEmpty()) {
            return new Tasks(Collections.emptyList(), Collections.emptyMap());
        }

        List<String> packages = new ArrayList<>();
        Map<String, Long> lastActiveAt = new HashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        String type = null;
        String packageName = null;
        long lastActive = 0L;
        // -1 = o dumpsys não disse. Vira "não descartar" no flush.
        int activities = -1;
        boolean insideBlock = false;

        for (String line : dumpsysOutput.split("\n")) {
            String trimmed = line.trim();

            if (trimmed.startsWith(BLOCK_PREFIX)) {
                flush(seen, packages, lastActiveAt, type, packageName, lastActive,
                        activities);
                type = valueAfter(trimmed, TYPE_KEY);
                packageName = null;
                lastActive = 0L;
                activities = -1;
                // `sz=` fica no fim da linha do Recent #N. Só nesta linha ele
                // conta: uma linha de detalhe que comece com sz não descreve a
                // task.
                String tamanho = valueAfter(trimmed, SIZE_KEY);
                if (tamanho != null) {
                    try {
                        activities = Integer.parseInt(trimBrace(tamanho));
                    } catch (NumberFormatException ignored) {
                        // Valor ilegível: o campo existe mas não se entende.
                        // Melhor mostrar o app do que escondê-lo por dúvida de
                        // parse.
                        activities = -1;
                    }
                }
                insideBlock = true;
                continue;
            }
            if (!insideBlock || trimmed.isEmpty()) {
                continue;
            }
            // Só a linha do componente e a do intent importam, e o filtro é
            // por conteúdo: a linha do intent começa com "i", e um
            // beginsWith("m") a descartava antes do fallback ter chance.
            if (trimmed.contains(LAST_ACTIVE_KEY)) {
                lastActive = parseMillis(valueAfter(trimmed, LAST_ACTIVE_KEY));
                continue;
            }

            boolean componentLine = trimmed.contains(COMPONENT_KEY);
            boolean intentLine = trimmed.startsWith("intent=");
            if (!componentLine && !intentLine) {
                continue;
            }

            String found = packageOf(valueAfter(trimmed, COMPONENT_KEY));
            if (found == null) {
                // O intent traz o mesmo componente em outra notação. Serve de
                // reserva para o caso de o bloco não ter a linha de componente.
                found = packageOf(valueAfter(intentOf(line), COMPONENT_FALLBACK_KEY));
            }
            if (found != null) {
                packageName = found;
            }
        }
        flush(seen, packages, lastActiveAt, type, packageName, lastActive, activities);
        return new Tasks(packages, lastActiveAt);
    }

    /** O dumpsys escreve `208466837 (inactive for 0s)`: só o número importa. */
    private static long parseMillis(@Nullable String raw) {
        if (raw == null) {
            return 0L;
        }
        int paren = raw.indexOf(' ');
        String digits = paren < 0 ? raw : raw.substring(0, paren);
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            // Instante ilegível: 0, que trata a dispensa como mais nova que a
            // task e mantém o app escondido. Errar para esconder é melhor que
            // errar para mostrar um app que a pessoa mandou tirar.
            return 0L;
        }
    }

    /** Fecha o bloco atual, se ele for um app. */
    private static void flush(@NonNull Set<String> seen,
                              @NonNull List<String> packages,
                              @NonNull Map<String, Long> lastActiveAt,
                              @Nullable String type,
                              @Nullable String packageName,
                              long lastActive,
                              int activities) {
        if (packageName == null
                || NON_APP_TASK_TYPES.contains(type)
                || OUR_PACKAGE.equals(packageName)
                // Task fantasma: o dumpsys lista a task do app encerrado, mas
                // com sz=0; sem esta linha, fechar, sair e voltar trazia o app
                // de volta. `sz` ausente não descarta ninguém.
                || activities == 0
                || !seen.add(packageName)) {
            return;
        }
        packages.add(packageName);
        lastActiveAt.put(packageName, lastActive);
    }

    /**
     * Tira a chave que fecha a linha: `sz=0` colado viraria `"0}"`, que não é
     * número, e a task fantasma passaria como se fosse app aberto.
     */
    @NonNull
    private static String trimBrace(@NonNull String valor) {
        int fim = valor.length();
        while (fim > 0) {
            char c = valor.charAt(fim - 1);
            if (c == '}' || c == ')' || c == ',') {
                fim--;
                continue;
            }
            break;
        }
        return valor.substring(0, fim);
    }

    /** O trecho entre chaves da linha `intent={...}`, ou null se não houver. */
    @Nullable
    private static String intentOf(@NonNull String line) {
        int open = line.indexOf("intent={");
        if (open < 0) {
            return null;
        }
        int close = line.indexOf('}', open);
        return close < 0 ? null : line.substring(open, close);
    }

    /**
     * O primeiro valor de `key` na linha, cortado no espaço. Tolerante a linha
     * nula porque o fallback do componente vem de um bloco sem linha de intent.
     */
    @Nullable
    private static String valueAfter(@Nullable String line, @NonNull String key) {
        if (line == null) {
            return null;
        }
        int at = line.indexOf(key);
        if (at < 0) {
            return null;
        }
        int from = at + key.length();
        int to = line.indexOf(' ', from);
        return to < 0 ? line.substring(from) : line.substring(from, to);
    }

    /** `com.discord/.main.MainActivity` → `com.discord`. */
    @Nullable
    private static String packageOf(@Nullable String component) {
        if (component == null || component.isEmpty()) {
            return null;
        }
        int slash = component.indexOf('/');
        return slash < 0 ? component : component.substring(0, slash);
    }
}