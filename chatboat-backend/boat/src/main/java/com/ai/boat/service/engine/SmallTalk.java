package com.ai.boat.service.engine;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Typo-tolerant small talk: "hye", "hlooo", "kohomd da", "thnx", "who r u", "ok", "bye" ...
 * Runs before the FAQ / symptom matching so chit-chat never falls into the "couldn't match" reply.
 * To teach it a new word, add it to the matching set below (repeated letters are collapsed on both sides).
 */
public final class SmallTalk {
    private SmallTalk() {}

    public enum Intent { GREETING, THANKS, BYE, WHO, ACK }

    private static final int MAX_TOKENS = 7;

    private static final Set<String> FILLER = collapseAll(
            "da", "machan", "machang", "mchn", "bro", "bn", "aiya", "akka", "sir", "madam", "bot", "there", "assistant",
            "vahana", "oya", "oyata", "oyaata", "oyat", "oyt", "oyage", "ubata", "ube", "ubage", "please", "pls", "plz", "aney", "ane", "nangi", "thambi", "anna", "nanba", "mate",
            "everyone", "all", "again");

    private static final Set<String> GREET_CORE = collapseAll(
            "hi", "hy", "hye", "hey", "hay", "hai", "hello", "hllo", "hlo", "hlw", "hllw", "yo", "sup", "wassup",
            "ayubowan", "ayubowa", "kohomada", "kohomd", "kohmd", "kohoma", "kohomda", "kohmda", "vanakkam", "vannakam",
            "namaste", "gud", "morning", "afternoon", "evening", "night", "gm", "gn", "how", "hw",
            "හෙලෝ", "ආයුබෝවන්", "කොහොමද", "வணக்கம்", "எப்படி");
    private static final Set<String> GREET_EXTRA = collapseAll(
            "good", "are", "you", "u", "r", "doing", "today", "epdi", "eppadi", "irukinga", "irukeenga", "irukkinga",
            "supiri", "hodai", "ok", "sanipa", "sanipe", "sanipaa", "hondai", "hodin", "inne", "inna", "ithin", "kohomada");

    private static final Set<String> THANKS_CORE = collapseAll(
            "thanks", "thank", "thx", "tnx", "thnx", "tq", "ty", "istuti", "isthuthi", "stuti", "sthuthi", "nandri",
            "ස්තුතියි", "ස්තුති", "நன்றி");
    private static final Set<String> THANKS_EXTRA = collapseAll(
            "you", "u", "so", "much", "a", "lot", "very", "ok", "okay", "got", "it", "that", "helped", "great", "bn", "ane");

    private static final Set<String> BYE_CORE = collapseAll(
            "bye", "goodbye", "gbye", "bubye", "tata", "seeya", "cya", "later", "poitu", "yanawa");
    private static final Set<String> BYE_EXTRA = collapseAll(
            "good", "see", "you", "u", "soon", "take", "care", "now", "i", "am", "going", "ok", "okay");

    private static final Set<String> ACK = collapseAll(
            "ok", "okay", "oky", "oke", "okk", "ow", "owu", "ohh", "oh", "aha", "hari", "harii", "hmm", "hm", "aa", "cool",
            "fine", "nice", "good", "super", "supiri", "hodai", "alright", "sure", "yes", "yeah", "yep", "ya", "ඔව්", "හරි", "சரி");

    private static final Pattern WHO = Pattern.compile(
            "^(who (are|r) (you|u|this)( bot)?|what (are|r) (you|u)|(what|wat) (can|do) (you|u) do|how (can|do) (you|u) (help|work)( me)?|"
                    + "help( me)?|udaw( karanna)?|udau|udavvak( karanna)?|"
                    + "oya?a? (kawda|kauda|kawuda|kavda|kavuda|mokakda|mokada|mokd|mokkd)|(kawda|kauda|kawuda) oya?a?|"
                    + "ඔයා කවුද|ඔබ කවුද|උදව්|நீ யார்|நீங்கள் யார்|உதவி)$");

    /** The intent of a short chit-chat message, or empty when it should go through the normal matching. */
    public static Optional<Intent> classify(String message) {
        if (message == null) return Optional.empty();
        List<String> tokens = tokens(message);
        if (tokens.isEmpty() || tokens.size() > MAX_TOKENS) return Optional.empty();

        String joined = String.join(" ", tokens);
        if (WHO.matcher(joined).matches()) return Optional.of(Intent.WHO);
        if (joined.equals("se you") || joined.equals("se u") || joined.equals("take care")) return Optional.of(Intent.BYE);

        List<String> rest = tokens.stream().filter(t -> !FILLER.contains(t)).toList();
        if (rest.isEmpty()) return Optional.empty();

        // order matters: "good bye" must not be a greeting, "thank you" must not be a greeting
        if (covers(rest, BYE_CORE, BYE_EXTRA)) return Optional.of(Intent.BYE);
        if (covers(rest, THANKS_CORE, THANKS_EXTRA)) return Optional.of(Intent.THANKS);
        if (covers(rest, GREET_CORE, GREET_EXTRA)) return Optional.of(Intent.GREETING);
        if (rest.stream().allMatch(t -> fuzzyIn(t, ACK))) return Optional.of(Intent.ACK);
        return Optional.empty();
    }

    /** Every token is a known word and at least one is a "core" word. */
    private static boolean covers(List<String> tokens, Set<String> core, Set<String> extra) {
        boolean hasCore = false;
        for (String t : tokens) {
            if (fuzzyIn(t, core)) hasCore = true;
            else if (!fuzzyIn(t, extra)) return false;
        }
        return hasCore;
    }

    /** Exact match, or one typo (swap / missing / extra / wrong letter) for words of 5+ letters. */
    private static boolean fuzzyIn(String token, Set<String> words) {
        if (words.contains(token)) return true;
        if (token.length() < 5) return false;
        for (String w : words) {
            if (w.length() >= 5 && Math.abs(w.length() - token.length()) <= 1 && distance(token, w) <= 1) return true;
        }
        return false;
    }

    private static List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}\\u200d\\u200c]+")) {
            if (!w.isEmpty()) out.add(collapse(w));
        }
        return out;
    }

    /** "hiii" -> "hi", "helloooo" -> "helo" (Latin letters only, so Sinhala / Tamil are untouched). */
    static String collapse(String w) {
        return w.replaceAll("([a-z])\\1+", "$1");
    }

    private static Set<String> collapseAll(String... words) {
        Set<String> s = new HashSet<>();
        for (String w : words) s.add(collapse(w));
        return Set.copyOf(s);
    }

    /** Optimal string alignment distance (insert, delete, replace, swap of two neighbours = 1). */
    static int distance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}