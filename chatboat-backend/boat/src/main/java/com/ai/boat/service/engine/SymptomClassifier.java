package com.ai.boat.service.engine;

import com.ai.boat.entity.MaintenanceGuide;
import com.ai.boat.repository.MaintenanceGuideRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Our own trained AI model - no external API, no API key.
 *
 * A Multinomial Naive Bayes text classifier (unigrams + bigrams) that learns to map a
 * free-text symptom description to a maintenance guide. It is trained at start-up from:
 *   1. the maintenance_guides table (title, symptoms, summary, causes), and
 *   2. extra labelled examples in src/main/resources/ai/training-data.csv (slug,text),
 *      where the team can add Sinhala / Singlish / English phrases to make it smarter.
 * It retrains automatically when the number of guides changes.
 */
@Component
public class SymptomClassifier {

    private static final Logger log = LoggerFactory.getLogger(SymptomClassifier.class);

    private static final String TRAINING_FILE = "ai/training-data.csv";
    private static final double ALPHA = 0.5;          // Laplace smoothing
    private static final double MIN_PROBABILITY = 0.30; // ignore weak predictions
    private static final double MIN_COVERAGE = 0.25;    // at least this share of the message must be words/grams the model knows
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "is", "are", "was", "my", "i", "it", "its", "to", "of", "and", "in", "on",
            "at", "when", "with", "for", "me", "this", "that", "there", "has", "have", "been", "be", "very",
            "ekak", "eka", "mage", "mata", "oya", "ne", "da");

    /** Different spellings of the same Singlish word -> one canonical form (used for FAQ phrases AND user questions). */
    private static final Map<String, String> VARIANTS = Map.ofEntries(
            Map.entry("nene", "na"), Map.entry("nane", "na"), Map.entry("nehe", "na"), Map.entry("nae", "na"),
            Map.entry("naa", "na"), Map.entry("naha", "na"), Map.entry("nah", "na"),
            Map.entry("pennne", "penne"), Map.entry("pennanne", "penne"), Map.entry("pennenne", "penne"),
            Map.entry("pennena", "penne"), Map.entry("pennane", "penne"), Map.entry("penne", "penne"), Map.entry("penenne", "penne"),
            Map.entry("thawama", "thama"), Map.entry("thamai", "thama"), Map.entry("thmai", "thama"), Map.entry("thm", "thama"));

    private final MaintenanceGuideRepository guides;

    private Map<String, MaintenanceGuide> bySlug = Map.of();
    private Map<String, Map<String, Double>> wordCounts = Map.of();
    private Map<String, Double> totalWords = Map.of();
    private Map<String, Double> labelWeight = Map.of();
    private Set<String> vocabulary = Set.of();
    private double allWeight;
    private long trainedOnGuides = -1;

    public SymptomClassifier(MaintenanceGuideRepository guides) {
        this.guides = guides;
    }

    /** Returns the most likely guides for the text, best first (empty if the model is not confident). */
    public synchronized List<MaintenanceGuide> predict(String text, int limit) {
        ensureTrained();
        if (text == null || bySlug.isEmpty()) return List.of();

        List<String> all = features(text);
        List<String> known = all.stream().filter(vocabulary::contains).toList();
        // A single shared letter-chunk in an unrelated sentence must not trigger an answer.
        if (known.isEmpty() || (double) known.size() / all.size() < MIN_COVERAGE) return List.of();

        Map<String, Double> logScore = new HashMap<>();
        double v = vocabulary.size();
        for (String label : bySlug.keySet()) {
            double lp = Math.log(labelWeight.getOrDefault(label, 0.1) / allWeight);
            Map<String, Double> counts = wordCounts.getOrDefault(label, Map.of());
            double total = totalWords.getOrDefault(label, 0.0);
            for (String f : known) {
                lp += Math.log((counts.getOrDefault(f, 0.0) + ALPHA) / (total + ALPHA * v));
            }
            logScore.put(label, lp);
        }

        // softmax -> probabilities
        double max = Collections.max(logScore.values());
        double sum = 0;
        Map<String, Double> prob = new HashMap<>();
        for (var e : logScore.entrySet()) {
            double p = Math.exp(e.getValue() - max);
            prob.put(e.getKey(), p);
            sum += p;
        }
        final double norm = sum;
        return prob.entrySet().stream()
                .map(e -> Map.entry(e.getKey(), e.getValue() / norm))
                .filter(e -> e.getValue() >= MIN_PROBABILITY)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(e -> bySlug.get(e.getKey()))
                .toList();
    }

    public synchronized void retrain() {
        trainedOnGuides = -1;
        ensureTrained();
    }

    // ---------------------------------------------------------------- training

    private void ensureTrained() {
        long count = guides.count();
        if (count == trainedOnGuides) return;

        Map<String, MaintenanceGuide> slugs = new HashMap<>();
        Map<String, Map<String, Double>> counts = new HashMap<>();
        Map<String, Double> totals = new HashMap<>();
        Map<String, Double> weights = new HashMap<>();
        Set<String> vocab = new HashSet<>();

        for (MaintenanceGuide g : guides.findAll()) {
            String slug = g.getSlug();
            if (slug == null || slug.isBlank()) continue;
            slugs.put(slug, g);
            addDoc(slug, g.getTitle(), 2.0, counts, totals, weights, vocab);
            if (g.getSymptoms() != null) {
                for (String phrase : g.getSymptoms().split(",")) {
                    addDoc(slug, phrase, 3.0, counts, totals, weights, vocab);
                }
            }
            addDoc(slug, g.getSummary(), 1.0, counts, totals, weights, vocab);
            addDoc(slug, g.getPossibleCauses(), 0.5, counts, totals, weights, vocab);
        }

        int extra = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new ClassPathResource(TRAINING_FILE).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.toLowerCase(Locale.ROOT).startsWith("slug,")) continue;
                int comma = line.indexOf(',');
                if (comma < 1) continue;
                String slug = line.substring(0, comma).trim();
                if (!slugs.containsKey(slug)) {
                    log.warn("training-data.csv: unknown guide slug '{}' - skipped", slug);
                    continue;
                }
                addDoc(slug, line.substring(comma + 1), 3.0, counts, totals, weights, vocab);
                extra++;
            }
        } catch (Exception e) {
            log.info("No extra training data loaded ({})", e.getMessage());
        }

        this.bySlug = slugs;
        this.wordCounts = counts;
        this.totalWords = totals;
        this.labelWeight = weights;
        this.vocabulary = vocab;
        this.allWeight = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        this.trainedOnGuides = count;
        log.info("SymptomClassifier trained: {} guides, {} extra examples, {} features",
                slugs.size(), extra, vocab.size());
    }

    private void addDoc(String slug, String text, double weight, Map<String, Map<String, Double>> counts,
                        Map<String, Double> totals, Map<String, Double> weights, Set<String> vocab) {
        if (text == null || text.isBlank()) return;
        Map<String, Double> c = counts.computeIfAbsent(slug, k -> new HashMap<>());
        for (String f : features(text)) {
            c.merge(f, weight, Double::sum);
            totals.merge(slug, weight, Double::sum);
            vocab.add(f);
        }
        weights.merge(slug, weight, Double::sum);
    }

    // ---------------------------------------------------------------- features

    private static boolean isIndic(String w) {
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if ((c >= 0x0B80 && c <= 0x0BFF) || (c >= 0x0D80 && c <= 0x0DFF)) return true;
        }
        return false;
    }

    /**
     * English / Singlish words -> lightly stemmed unigrams + bigrams.
     * Sinhala / Tamil words -> character 3-grams, so suffix changes (e.g. "තිරිංග" / "තිරිංගය" / "තිරිංග එක") still match.
     */
    static List<String> features(String text) {
        text = SinglishNormalizer.canon(text);
        List<String> grams = new ArrayList<>();
        List<String> words = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}\\u200d\\u200c]+")) {
            if (w.isEmpty()) continue;
            if (isIndic(w)) {
                String p = "^" + w + "$";
                if (p.length() <= 4) grams.add("#" + p);
                for (int i = 0; i + 3 <= p.length() && p.length() > 4; i++) grams.add("#" + p.substring(i, i + 3));
            } else {
                if (w.length() < 2 || STOP_WORDS.contains(w)) continue;
                words.add(stem(VARIANTS.getOrDefault(w, w)));
            }
        }
        List<String> out = new ArrayList<>(grams);
        out.addAll(words);
        for (int i = 0; i + 1 < words.size(); i++) out.add(words.get(i) + "_" + words.get(i + 1));
        return out;
    }

    private static String stem(String w) {
        if (w.length() > 5 && w.endsWith("ing")) return w.substring(0, w.length() - 3);
        if (w.length() > 4 && w.endsWith("ed")) return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss")) return w.substring(0, w.length() - 1);
        return w;
    }
}