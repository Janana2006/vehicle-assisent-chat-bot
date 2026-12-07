package com.ai.boat.service.engine;

import com.ai.boat.util.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Answers questions about the Vahana platform (accounts, finding services, inspections, selling, emergencies...).
 * The knowledge is read from markdown files in src/main/resources/ai/:
 *   vahana_bot_knowledge_v2.md  - English (the master file; "### Question" + "*Also asked as:*" + answer)
 *   vahana_bot_knowledge_si.md  - Sinhala answers, each with "*Id:* <the English question>"
 *   vahana_bot_knowledge_ta.md  - Tamil answers, same format
 * No external AI service: questions are matched with idf-weighted cosine similarity (our own retrieval model).
 * To add or translate an answer, just edit the markdown files and restart.
 */
@Component
public class FaqEngine {

    public record Match(String id, String title, String answer, boolean inLanguage, boolean guide, String urgency, double score,
                        double runnerUp, String runnerUpTitle) {}

    private static final Logger log = LoggerFactory.getLogger(FaqEngine.class);
    private static final String[][] FILES = {
            {"en", "ai/vahana_bot_knowledge_v2.md"}, {"si", "ai/vahana_bot_knowledge_si.md"}, {"ta", "ai/vahana_bot_knowledge_ta.md"}};
    private static final Pattern ITALIC = Pattern.compile("(?<!\\*)\\*(?!\\*)([^*\\n]+?)(?<!\\*)\\*(?!\\*)");
    private static final String AD_NOT_SHOWING = "how-long-until-my-ad-is-published";
    private static final Set<String> EMERGENCY = Set.of("my-car-broke-down-what-do-i-do", "i-broke-down-on-the-expressway",
            "i-had-an-accident", "my-brakes-failed-while-driving", "i-smell-petrol-in-the-car");

    private static final class Entry {
        final String id; boolean guide;
        final Map<String, String> answers = new HashMap<>();
        final Map<String, String> titles = new HashMap<>();
        final List<String> phrases = new ArrayList<>();
        Entry(String id) { this.id = id; }
    }

    private static final class Phrase {
        final Entry entry; final Set<String> feats; double norm;
        Phrase(Entry entry, Set<String> feats) { this.entry = entry; this.feats = feats; }
    }

    private static final class Cur {
        String heading, idText; boolean skip, care;
        final StringBuilder body = new StringBuilder();
        final List<String> also = new ArrayList<>();
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final List<Phrase> phrases = new ArrayList<>();
    private final Map<String, Double> idf = new HashMap<>();
    private double maxIdf = 1;
    private boolean loaded;

    /** Best matching FAQ entry for the text (answer in the requested language when a translation exists). */
    public synchronized Optional<Match> find(String text, String lang) {
        ensureLoaded();
        if (text == null || phrases.isEmpty()) return Optional.empty();
        // "mage ad eka thama penne nene" and every spelling of it -> the ad-review answer, independent of the phrase files
        Entry adEntry = SinglishNormalizer.adNotShowing(text) ? entries.get(AD_NOT_SHOWING) : null;
        if (adEntry != null) return Optional.of(toMatch(adEntry, lang, 1.0, 0, null));
        Set<String> q = new HashSet<>(features(text, true));
        if (q.isEmpty()) return Optional.empty();

        double qn = 0;
        for (String f : q) { double w = idf.getOrDefault(f, maxIdf); qn += w * w; }
        qn = Math.sqrt(qn);

        Entry best = null;
        double bestScore = 0;
        Map<Entry, Double> perEntry = new HashMap<>();
        for (Phrase p : phrases) {
            double dot = 0;
            for (String f : q) {
                Double w = idf.get(f);
                if (w != null && p.feats.contains(f)) dot += w * w;
            }
            if (dot == 0) continue;
            double s = dot / (p.norm * qn);
            perEntry.merge(p.entry, s, Math::max);
            if (s > bestScore) { bestScore = s; best = p.entry; }
        }
        if (best == null) return Optional.empty();
        // how close the second-best DIFFERENT entry is: a close second means the bot is guessing
        double runnerUp = 0;
        Entry second = null;
        for (Map.Entry<Entry, Double> e : perEntry.entrySet()) {
            if (e.getKey() != best && e.getValue() > runnerUp) { runnerUp = e.getValue(); second = e.getKey(); }
        }
        return Optional.of(toMatch(best, lang, bestScore, runnerUp, second));
    }

    private Match toMatch(Entry best, String lang, double score, double runnerUp, Entry second) {
        String l = Lang.normalize(lang);
        String answer = best.answers.get(l);
        boolean inLanguage = answer != null;
        if (answer == null) answer = best.answers.get("en");
        if (answer == null) answer = best.answers.values().iterator().next();
        String title = best.titles.getOrDefault(l, best.titles.getOrDefault("en", best.id));
        return new Match(best.id, title, answer, inLanguage, best.guide,
                EMERGENCY.contains(best.id) ? "HIGH" : "LOW", score, runnerUp,
                second == null ? null : second.titles.getOrDefault(l, second.titles.getOrDefault("en", second.id)));
    }

    /** Latin words used in the FAQ phrases (word -> how often). QueryCleaner uses them to fix typos in questions. */
    public synchronized Map<String, Integer> knownWords() {
        ensureLoaded();
        Map<String, Integer> out = new HashMap<>();
        for (Entry e : entries.values()) {
            for (String p : e.phrases) {
                for (String w : p.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
                    if (w.length() >= 3) out.merge(w, 1, Integer::sum);
                }
            }
        }
        return out;
    }


    // ------------------------------------------------------------------ typo-proof features

    private static final Set<String> FAQ_STOP = Set.of("the", "a", "an", "is", "are", "was", "my", "i", "it", "its", "to", "of",
            "and", "in", "on", "at", "when", "with", "for", "me", "this", "that", "there", "has", "have", "been", "be", "very",
            "ekak", "eka", "mage", "mata", "oya", "ne", "da");

    /** Consonants only, repeats collapsed, m = n: "kohomada", "kohomd" and "kohmda" all give "khnd". */
    static String skeleton(String w) {
        return w.replaceAll("[aeiou]", "").replaceAll("(.)\\1+", "$1").replace('m', 'n');
    }

    /**
     * The normal word features PLUS typo-proof ones for English / Singlish words: the consonant skeleton of every word,
     * skeleton pairs, skeleton letter-pairs and the first 4 letters. People type "kohomd", "krnn", "chnge", "pasword" -
     * their words are never identical to the knowledge file, but their skeletons / beginnings are.
     */
    static Set<String> faqFeatures(String text) {
        return features(text, false);
    }

    /**
     * query = true also glues neighbouring words together ("hd ganna" -> "hdganna"), because people split Singlish
     * words in odd places: "hadaganne" is typed "hd gnne", "puluwan" is typed "plu wan".
     */
    static Set<String> features(String text, boolean query) {
        text = SinglishNormalizer.canon(text);
        Set<String> out = new HashSet<>(SymptomClassifier.features(text));
        List<String> skeletons = new ArrayList<>();
        List<String> latin = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}\\u200d\\u200c]+")) {
            if (w.length() < 2 || FAQ_STOP.contains(w) || !isLatin(w)) continue;
            latin.add(w);
            String sk = skeleton(w);
            if (!sk.isEmpty()) {
                skeletons.add(sk);
                out.add("s:" + sk);
            }
            if (w.length() >= 3 && sk.length() >= 3) {
                String p = "^" + sk + "$";
                for (int i = 0; i + 2 <= p.length(); i++) out.add("g:" + p.substring(i, i + 2));
            }
            if (w.length() >= 5) out.add("p:" + w.substring(0, 4));
        }
        for (int i = 0; i + 1 < skeletons.size(); i++) out.add("s:" + skeletons.get(i) + "_" + skeletons.get(i + 1));
        if (query) {
            for (int i = 0; i + 1 < latin.size(); i++) {
                String glued = skeleton(latin.get(i) + latin.get(i + 1));
                if (glued.length() >= 3) out.add("s:" + glued);
            }
        }
        return out;
    }

    private static boolean isLatin(String w) {
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ loading

    private void ensureLoaded() {
        if (loaded) return;
        for (String[] f : FILES) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    new ClassPathResource(f[1]).getInputStream(), StandardCharsets.UTF_8))) {
                List<String> lines = new ArrayList<>();
                String line;
                while ((line = r.readLine()) != null) lines.add(line);
                parse(f[0], lines);
            } catch (Exception e) {
                log.warn("FAQ file {} not loaded ({})", f[1], e.getMessage());
            }
        }
        index();
        loaded = true;
        log.info("FaqEngine loaded {} questions, {} phrases", entries.size(), phrases.size());
    }

    private void parse(String lang, List<String> lines) {
        Cur cur = null;
        boolean skip = false, care = false;
        for (String raw : lines) {
            String line = raw.stripTrailing();
            if (line.startsWith("### ")) {
                flush(lang, cur);
                cur = new Cur();
                cur.heading = line.substring(4).trim();
                cur.skip = skip;
                cur.care = care;
            } else if (line.startsWith("## ")) {
                flush(lang, cur);
                cur = null;
                String s = line.substring(3).toLowerCase(Locale.ROOT);
                skip = lang.equals("en") && s.startsWith("sinhala / singlish"); // those answers live in the _si file
                care = s.startsWith("car care guides");
            } else if (line.startsWith("# ")) {
                flush(lang, cur);
                cur = null;
            } else if (cur != null) {
                if (line.startsWith("*Also asked as:*")) {
                    for (String a : line.substring(16).split(" / ")) {
                        if (!a.isBlank()) cur.also.add(a.trim());
                    }
                } else if (line.startsWith("*Id:*")) {
                    cur.idText = line.substring(5).trim();
                } else {
                    cur.body.append(line).append('\n');
                }
            }
        }
        flush(lang, cur);
    }

    private void flush(String lang, Cur c) {
        if (c == null || c.skip) return;
        String idSource = lang.equals("en") ? c.heading : c.idText;
        if (idSource == null) return;

        List<String> keywords = new ArrayList<>();
        StringBuilder answer = new StringBuilder();
        for (String l : c.body.toString().split("\n")) {
            if (l.startsWith("**You may notice:**")) {
                for (String k : l.substring(19).split(",")) {
                    if (!k.isBlank()) keywords.add(k.trim());
                }
            } else {
                answer.append(l).append('\n');
            }
        }
        String text = ITALIC.matcher(answer.toString().trim().replaceAll("\n{3,}", "\n\n")).replaceAll("$1");
        if (text.isEmpty()) return;

        Entry e = entries.computeIfAbsent(slug(idSource), Entry::new);
        e.guide |= c.care;
        e.answers.put(lang, text);
        e.titles.put(lang, c.heading);
        e.phrases.add(c.heading);
        e.phrases.addAll(c.also);
        e.phrases.addAll(keywords);
        // Every Sinhala-script question also gets a Singlish copy, so people who type it in English letters
        // (with typos) still find it: "Password එක වෙනස් කරන්නේ කොහොමද?" -> "Password eka wenas karanne kohomada?"
        List<String> sinhala = new ArrayList<>();
        sinhala.add(c.heading);
        sinhala.addAll(c.also);
        sinhala.addAll(keywords);
        for (String p : sinhala) {
            if (SinhalaRomanizer.hasSinhala(p)) e.phrases.add(SinhalaRomanizer.toSinglish(p));
        }
    }

    private void index() {
        phrases.clear();
        idf.clear();
        Map<String, Integer> df = new HashMap<>();
        for (Entry e : entries.values()) {
            for (String p : e.phrases) {
                Set<String> f = new HashSet<>(faqFeatures(p));
                if (f.isEmpty()) continue;
                phrases.add(new Phrase(e, f));
                for (String x : f) df.merge(x, 1, Integer::sum);
            }
        }
        int n = phrases.size();
        for (var d : df.entrySet()) idf.put(d.getKey(), Math.log(1.0 + (double) n / d.getValue()));
        maxIdf = Math.log(1.0 + n);
        for (Phrase p : phrases) {
            double s = 0;
            for (String f : p.feats) { double w = idf.get(f); s += w * w; }
            p.norm = Math.sqrt(s);
        }
    }

    static String slug(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }
}