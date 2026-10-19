package com.minimal.launcher.apps;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** A regra da busca: qual app responde ao texto digitado, em que ordem — igual, começa,
 *  começa uma palavra, contém, ou as letras na ordem ("tk" acha "TikTok"). A lista
 *  inteira volta, porque a tela conta os que ficaram de fora. */
public final class AppSearch {

    /** Acento decomposto e separado: "cafe" precisa casar com "Café". Compilado uma vez:
     *  replaceAll recompila o padrão a cada chamada, e a normalização roda para todo app. */
    private static final Pattern DIACRITICS =
            Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    /** Ordem de preferência: menor vence. */
    private static final int EXACT = 0;
    private static final int PREFIX = 1;
    private static final int WORD_PREFIX = 2;
    private static final int CONTAINS = 3;
    private static final int SUBSEQUENCE = 4;

    /** Mínimo de caracteres para a busca por subsequência: com um só quase todo nome casaria. */
    private static final int MIN_SUBSEQUENCE_QUERY = 2;

    private static final Comparator<Match> BY_RELEVANCE = (left, right) -> {
        if (left.rank != right.rank) {
            return left.rank - right.rank;
        }
        // Empate de força: importa onde o texto cai no nome, e nomes curtos ganham
        // de nomes longos porque têm menos onde o usuário se perdeu.
        if (left.position != right.position) {
            return left.position - right.position;
        }
        int byLength = left.entry.normalizedLabel.length()
                - right.entry.normalizedLabel.length();
        if (byLength != 0) {
            return byLength;
        }
        // Último recurso, para a ordem não depender de como a lista chegou.
        return left.entry.normalizedLabel.compareTo(right.entry.normalizedLabel);
    };

    /** Recebe o resultado, sempre na main thread. */
    public interface Callback {
        void onMatches(@NonNull List<AppEntry> matches);
    }

    private AppSearch() {
    }

    /** Minúsculas e sem acento. O rótulo normalizado é calculado uma vez, na criação do app. */
    @NonNull
    public static String normalize(@NonNull String value) {
        String lower = value.toLowerCase(Locale.getDefault());
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("");
    }

    /** Apps que respondem à query, do mais provável para o menos. O desempate final é
     *  só comparação simples de string, para a ordem ser sempre a mesma. */
    @NonNull
    public static List<AppEntry> rank(@NonNull String query, @NonNull List<AppEntry> apps) {
        String needle = normalize(query);
        if (needle.isEmpty()) {
            return Collections.emptyList();
        }

        List<Match> matches = new ArrayList<>();
        for (AppEntry entry : apps) {
            Match match = match(entry, needle);
            if (match != null) {
                matches.add(match);
            }
        }
        Collections.sort(matches, BY_RELEVANCE);

        List<AppEntry> ranked = new ArrayList<>(matches.size());
        for (Match match : matches) {
            ranked.add(match.entry);
        }
        return ranked;
    }

    /** Como este app responde a este texto, ou null se não responde. */
    @Nullable
    private static Match match(@NonNull AppEntry entry, @NonNull String needle) {
        String haystack = entry.normalizedLabel;

        if (haystack.equals(needle)) {
            return new Match(entry, EXACT, 0);
        }
        if (haystack.startsWith(needle)) {
            return new Match(entry, PREFIX, 0);
        }

        int at = haystack.indexOf(needle);
        if (at > 0 && startsWord(haystack, at)) {
            return new Match(entry, WORD_PREFIX, at);
        }
        if (at > 0) {
            return new Match(entry, CONTAINS, at);
        }

        if (needle.length() >= MIN_SUBSEQUENCE_QUERY) {
            int start = subsequenceStart(haystack, needle);
            if (start >= 0) {
                return new Match(entry, SUBSEQUENCE, start);
            }
        }
        return null;
    }

    /** A posição começa uma palavra? "google play" tem fronteira em "play". */
    private static boolean startsWord(@NonNull String haystack, int at) {
        return at == 0 || !Character.isLetterOrDigit(haystack.charAt(at - 1));
    }

    /** Posição da primeira letra casada, se todas as letras do texto aparecerem na ordem. */
    private static int subsequenceStart(@NonNull String haystack, @NonNull String needle) {
        int first = -1;
        int cursor = 0;
        for (int i = 0; i < needle.length(); i++) {
            int at = haystack.indexOf(needle.charAt(i), cursor);
            if (at < 0) {
                return -1;
            }
            if (first < 0) {
                first = at;
            }
            cursor = at + 1;
        }
        return first;
    }

    /** Um app e o quanto ele casa com o texto. */
    private static final class Match {
        final AppEntry entry;
        final int rank;
        final int position;

        Match(AppEntry entry, int rank, int position) {
            this.entry = entry;
            this.rank = rank;
            this.position = position;
        }
    }
}