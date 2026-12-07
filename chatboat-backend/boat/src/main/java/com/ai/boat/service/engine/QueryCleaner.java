package com.ai.boat.service.engine;

import com.ai.boat.entity.MaintenanceGuide;
import com.ai.boat.repository.MaintenanceGuideRepository;
import com.ai.boat.util.Lang;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fixes chat shorthand and typos in a question BEFORE it is matched ("mt" -> "mata", "braek" -> "brake",
 * "engin" -> "engine"). Typos are corrected towards words that really appear in our FAQ files and guides,
 * so the bot only "fixes" a word when it is sure. Known Singlish / Tanglish words are never touched.
 *
 * To add a shorthand, put it in SHORTHAND below. To teach it new vehicle words, just write them into the
 * knowledge files / guides - it learns its vocabulary from there.
 */
@Component
public class QueryCleaner {

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+");

    /** Chat shorthand -> normal word. */
    private static final Map<String, String> SHORTHAND = Map.ofEntries(
            Map.entry("mt", "mata"), Map.entry("oyt", "oyata"), Map.entry("oyta", "oyata"),
            Map.entry("puluwn", "puluwan"), Map.entry("pluwn", "puluwan"), Map.entry("plwn", "puluwan"),
            Map.entry("wge", "wage"), Map.entry("wg", "wage"), Map.entry("krnn", "karanna"), Map.entry("krnna", "karanna"),
            Map.entry("kiyla", "kiyala"), Map.entry("mkd", "mokada"), Map.entry("mkda", "mokakda"), Map.entry("ekk", "ekak"),
            Map.entry("brk", "brake"), Map.entry("brks", "brakes"), Map.entry("engn", "engine"), Map.entry("tyr", "tyre"),
            Map.entry("tire", "tyre"), Map.entry("tires", "tyres"), Map.entry("btry", "battery"), Map.entry("batry", "battery"),
            Map.entry("clch", "clutch"), Map.entry("gearbx", "gearbox"), Map.entry("veh", "vehicle"),
            // extra Singlish typos (me site ekem mokkd krnn puluwm)
            Map.entry("puluwm", "puluwan"), Map.entry("pluwm", "puluwan"), Map.entry("pulwm", "puluwan"),
            Map.entry("puluwmd", "puluwanda"), Map.entry("mokkd", "mokada"), Map.entry("mokkda", "mokada"),
            Map.entry("ekem", "eken"),
            Map.entry("kr", "karanna"), Map.entry("ek", "eka"), Map.entry("chnge", "change"), Map.entry("chng", "change"),
            Map.entry("kohomd", "kohomada"), Map.entry("kohmd", "kohomada"), Map.entry("kohomda", "kohomada"));

    private final FaqEngine faq;
    private final MaintenanceGuideRepository guides;

    private Map<String, Integer> vocab = Map.of();
    private Map<String, String> bySkeleton = Map.of();
    private long builtForGuides = -1;

    public QueryCleaner(FaqEngine faq, MaintenanceGuideRepository guides) {
        this.faq = faq;
        this.guides = guides;
    }

    public synchronized String clean(String text) {
        if (text == null || text.isBlank()) return text;
        text = SinglishNormalizer.fixAdWords(text); // "mage add eka" -> "mage ad eka"
        text = SinglishNormalizer.canon(text);      // one spelling for common Singlish words, BEFORE typo fixing ("hadaganne" must not become "hoyaganne")
        ensureVocabulary();
        return clean(text, vocab, bySkeleton, Lang::isRomanizedWord);
    }

    private void ensureVocabulary() {
        long count = guides.count();
        if (count == builtForGuides && !vocab.isEmpty()) return;
        Map<String, Integer> v = new HashMap<>(faq.knownWords());
        for (MaintenanceGuide g : guides.findAll()) {
            for (String s : new String[]{g.getTitle(), g.getSymptoms(), g.getSummary()}) {
                if (s == null) continue;
                for (String w : s.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
                    if (w.length() >= 3) v.merge(w, 1, Integer::sum);
                }
            }
        }
        this.vocab = v;
        this.bySkeleton = skeletonIndex(v);
        this.builtForGuides = count;
    }

    /** Pure function so it can be tested without Spring. */
    static String clean(String text, Map<String, Integer> vocab, Predicate<String> isSinglish) {
        return clean(text, vocab, skeletonIndex(vocab), isSinglish);
    }

    static String clean(String text, Map<String, Integer> vocab, Map<String, String> bySkeleton, Predicate<String> isSinglish) {
        Matcher m = WORD.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String w = m.group();
            String lower = w.toLowerCase(Locale.ROOT);
            String fixed = w;
            if (lower.chars().allMatch(c -> c >= 'a' && c <= 'z')) {
                if (SHORTHAND.containsKey(lower)) fixed = SHORTHAND.get(lower);
                else if (!vocab.containsKey(lower) && lower.length() >= 4) {
                    // 1) one typo away (never for known Singlish words)   2) same consonants: "krnne" -> "karanne", "kohomd" -> "kohomada"
                    String best = isSinglish.test(lower) ? null : closest(lower, vocab);
                    if (best == null) best = bySkeleton.get(skeleton(lower));
                    if (best != null) fixed = best;
                }
            }
            m.appendReplacement(out, Matcher.quoteReplacement(fixed));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** The consonants of a word, repeats collapsed: "karanne" and "krnne" both give "krn". */
    static String skeleton(String w) {
        // m and n are treated as the same letter (puluwm = puluwan, ekem = eken)
        return w.replaceAll("[aeiou]", "").replaceAll("(.)\\1+", "$1").replace('m', 'n');
    }

    /** consonant skeleton -> the most common vocabulary word with it (skeletons shared by equally common words are dropped). */
    static Map<String, String> skeletonIndex(Map<String, Integer> vocab) {
        Map<String, String> best = new HashMap<>();
        Map<String, Integer> bestFreq = new HashMap<>();
        Set<String> tied = new HashSet<>();
        for (Map.Entry<String, Integer> e : vocab.entrySet()) {
            String sk = skeleton(e.getKey());
            if (sk.length() < 3) continue;
            Integer cur = bestFreq.get(sk);
            if (cur == null || e.getValue() > cur) {
                best.put(sk, e.getKey());
                bestFreq.put(sk, e.getValue());
                tied.remove(sk);
            } else if (e.getValue().equals(cur)) {
                tied.add(sk);
            }
        }
        tied.forEach(best::remove);
        return best;
    }

    /** The vocabulary word one typo away (two for long words, same first letter); ties go to the more common word. */
    private static String closest(String word, Map<String, Integer> vocab) {
        int maxDist = word.length() >= 9 ? 2 : 1;
        String best = null;
        int bestDist = Integer.MAX_VALUE, bestFreq = -1;
        boolean tie = false;
        for (Map.Entry<String, Integer> e : vocab.entrySet()) {
            String c = e.getKey();
            if (c.charAt(0) != word.charAt(0) || Math.abs(c.length() - word.length()) > maxDist) continue;
            if (word.length() == 4 && c.length() != 5) continue; // 4-letter words: only fix ONE MISSING letter ("brak" -> "brake"); never swap letters ("heta" = tomorrow, not "heat")
            int d = SmallTalk.distance(word, c);
            if (d > maxDist) continue;
            int f = e.getValue();
            if (d < bestDist || (d == bestDist && f > bestFreq)) {
                best = c; bestDist = d; bestFreq = f; tie = false;
            } else if (d == bestDist && f == bestFreq) {
                tie = true;
            }
        }
        return tie ? null : best;
    }
}