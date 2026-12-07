package com.ai.boat.service.engine;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure helper (no Spring) that understands the many ways people type "my ad is not showing" in Singlish:
 * "mage ad eka thama penne nene", "mage add eka pennane nae", "ads eka display wenne na" ...
 * 1) fixAdWords: "add" / "adds" / "advert" typed for "ad" -> "ad" (only when the context shows it is an advert).
 * 2) adNotShowing: true when the message is clearly "my ad is not showing / not live / not approved yet".
 */
public final class SinglishNormalizer {
    private SinglishNormalizer() {}

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+");

    /** Words that come right BEFORE "add" when it really means an advert ("mage add eka"). */
    private static final Set<String> OWNER = Set.of("mage", "oyage", "oyaage", "ube", "ubage", "my", "me", "ape", "mata");
    /** Words that come right AFTER "add" when it really means an advert ("add eka"). */
    private static final Set<String> EKA = Set.of("eka", "ekak", "eke", "ekata", "eken", "ek", "ekath", "ekeh");

    private static final Set<String> AD_ALWAYS = Set.of("ads", "adds", "advert", "adverts", "advertisement", "advertisements", "adverticement");
    private static final Set<String> NEGATION = Set.of("na", "nae", "naa", "nane", "nene", "nehe", "naha", "nah", "nahe",
            "not", "nt", "no", "nathi", "nathuwa", "nethi", "nethuwa", "nemei");
    private static final Set<String> SHOW = Set.of("display", "displayed", "displaying", "visible", "showing", "show", "shown", "shows", "live");
    private static final Pattern PENNA = Pattern.compile("^pe+nn?[ae].*|^penn.*|^pena.*|^dakin.*|^dakn.*");
    private static final Pattern STATUS = Pattern.compile("^(publish|approv|review).*");

    /** "hoya ganne", "hoy gnne", "hoyaganna", "hoyanna" ... -> "hoyanne" (find / look for). */
    private static final Pattern FIND_VERB = Pattern.compile("\\bhoy(?:a|y)?\\s*g?a?nn?[ae]\\b", Pattern.CASE_INSENSITIVE);

    /**
     * One spelling for words people write in several ways, used for FAQ phrases AND questions alike:
     * "center" -> "centre", "lagama / langama" -> "langama", "hoy gnne / hoyaganna" -> "hoyanne".
     */
    public static String canon(String text) {
        if (text == null) return null;
        String t = FIND_VERB.matcher(text).replaceAll("hoyanne");
        t = t.replaceAll("(?i)\\bcenter(s?)\\b", "centre$1");
        t = t.replaceAll("(?i)\\bla?n?gamm?a\\b", "langama");
        t = t.replaceAll("(?i)\\bmokakda\\b", "mokada"); // mokakda / mokada / mokkd = one word
        t = t.replaceAll("(?i)\\bkara?nn?[ae]\\b", "karanna"); // karanne / karane / karanna = one word
        t = t.replaceAll("(?i)\\bga?nn?[ae]\\b", "ganna");       // ganne / gnne / ganna = one word
        // "hadaganne / hadagannawa / hd ganne" = "hadanne" (make): the "ga" of "-ganna" is optional when people type
        t = t.replaceAll("(?i)\\b(hada|hd)\\s*g?a?nn?[ae]\\b", "hadanna");
        t = t.replaceAll("(?i)\\b(\\p{L}{2,}a)ga(nn[ae]|nnawa)\\b", "$1$2"); // balaganne -> balanne, hoyaganne -> hoyanne
        return t;
    }

    /** "mage add eka thama penne nene" -> "mage ad eka thama penne nene". Everything else is left untouched. */
    public static String fixAdWords(String text) {
        if (text == null || text.isBlank()) return text;
        Matcher m = WORD.matcher(text);
        java.util.List<int[]> spans = new java.util.ArrayList<>();
        java.util.List<String> words = new java.util.ArrayList<>();
        while (m.find()) { spans.add(new int[]{m.start(), m.end()}); words.add(m.group().toLowerCase(Locale.ROOT)); }
        StringBuilder out = new StringBuilder();
        int last = 0;
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            boolean isAd = AD_ALWAYS.contains(w)
                    || (w.equals("add") && ((i > 0 && OWNER.contains(words.get(i - 1)))
                    || (i + 1 < words.size() && EKA.contains(words.get(i + 1)))));
            if (isAd) {
                out.append(text, last, spans.get(i)[0]).append("ad");
                last = spans.get(i)[1];
            }
        }
        out.append(text.substring(last));
        return out.toString();
    }

    /** True for "my ad is not showing / not visible / not live / not published yet" in English or Singlish. */
    public static boolean adNotShowing(String text) {
        if (text == null || text.isBlank()) return false;
        boolean ad = false, neg = false, sig = false;
        for (String w : fixAdWords(text).toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            if (w.isEmpty()) continue;
            if (w.equals("ad")) ad = true;
            else if (NEGATION.contains(w)) neg = true;
            else if (SHOW.contains(w) || PENNA.matcher(w).matches() || STATUS.matcher(w).matches()) sig = true;
        }
        return ad && neg && sig;
    }
}