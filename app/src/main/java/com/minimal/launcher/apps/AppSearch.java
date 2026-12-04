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

/** The search rule: which app answers the typed text, in what order — exact, starts,
 *  starts a word, contains, or the letters in order ("tk" finds "TikTok"). The whole
 *  list comes back, because the screen counts the ones left out. */
public final class AppSearch {

    /** Decomposed and separated accent: "cafe" has to match "Café". Compiled once:
     *  replaceAll recompiles the pattern on every call, and normalization runs for
     *  every app. */
    private static final Pattern DIACRITICS =
            Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    /** Preference order: lower wins. */
    private static final int EXACT = 0;
    private static final int PREFIX = 1;
    private static final int WORD_PREFIX = 2;
    private static final int CONTAINS = 3;
    private static final int SUBSEQUENCE = 4;

    /** Minimum characters for the subsequence search: with a single one almost every name would match. */
    private static final int MIN_SUBSEQUENCE_QUERY = 2;

    private static final Comparator<Match> BY_RELEVANCE = (left, right) -> {
        if (left.rank != right.rank) {
            return left.rank - right.rank;
        }
        // Strength tie: where the text lands in the name matters, and short names
        // beat long ones because there is less room for the user to get lost.
        if (left.position != right.position) {
            return left.position - right.position;
        }
        int byLength = left.entry.normalizedLabel.length()
                - right.entry.normalizedLabel.length();
        if (byLength != 0) {
            return byLength;
        }
        // Last resort, so the order does not depend on how the list arrived.
        return left.entry.normalizedLabel.compareTo(right.entry.normalizedLabel);
    };

    /** Receives the result, always on the main thread. */
    public interface Callback {
        void onMatches(@NonNull List<AppEntry> matches);
    }

    private AppSearch() {
    }

    /** Lowercase and accent-free. The normalized label is computed once, when the app entry is created. */
    @NonNull
    public static String normalize(@NonNull String value) {
        String lower = value.toLowerCase(Locale.getDefault());
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("");
    }

    /** Apps that answer the query, from most likely to least. The final tiebreak is
     *  plain string comparison, so the order is always the same. */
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

    /** How this app answers this text, or null if it does not. */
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

    /** Does the position start a word? "google play" has a boundary at "play". */
    private static boolean startsWord(@NonNull String haystack, int at) {
        return at == 0 || !Character.isLetterOrDigit(haystack.charAt(at - 1));
    }

    /** Position of the first matched letter, if every letter of the text appears in order. */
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

    /** An app and how well it matches the text. */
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
