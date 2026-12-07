package com.ai.boat.service.engine;

import com.ai.boat.entity.ChatSender;
import com.ai.boat.service.ReportScoring;

import com.ai.boat.dto.AiModels.*;
import com.ai.boat.dto.ChecklistEntry;
import com.ai.boat.entity.ConditionRating;
import com.ai.boat.entity.MaintenanceGuide;
import com.ai.boat.repository.MaintenanceGuideRepository;
import com.ai.boat.entity.Urgency;
import com.ai.boat.util.Lang;
import com.ai.boat.entity.ServiceCategory;
import com.ai.boat.repository.ServiceCategoryRepository;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Built-in assistant that works offline. It matches the user's symptoms against the
 * maintenance knowledge base (maintenance_guides table) and builds a structured answer.
 * It is also used to find reference guides for the Ollama engine (retrieval step).
 */
@Component
public class KnowledgeBaseEngine implements AiEngine {

    /** "Can you speak Sinhala / Tamil?" - answered in the user's own language. */
    private static final Pattern LANG_Q = Pattern.compile(
            ".*(sinhala|sinhalen|singhala|සිංහල|tamil|tamizh|thamil|தமிழ்|english|ඉංග්‍රීසි).*",
            Pattern.CASE_INSENSITIVE);

    /** Words that show the person is ASKING about language ability ("puluwanda", "can you", "kata karanna puluwan"...). */
    private static final Pattern LANG_ABILITY = Pattern.compile(
            ".*((?<![a-z])(can|could|speak|talk|know|pu+l+u*w\\w*|plu*w\\w*|kata\\w*|katha\\w*|mudiyuma|theriyuma)(?![a-z])"
                    + "|පුළුවන්|පුලුවන්|කතා|முடியுமா|தெரியுமா|பேச).*",
            Pattern.CASE_INSENSITIVE);

    /** Which language(s) the person named when asking about language ability. */
    private static final Pattern ASKS_SINHALA = Pattern.compile(".*(sinhal|singhal|සිංහල).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ASKS_TAMIL = Pattern.compile(".*(tamil|tamizh|thamil|தமிழ்).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ASKS_ENGLISH = Pattern.compile(".*(english|inglish|ඉංග්‍රීසි|ஆங்கிலம்).*", Pattern.CASE_INSENSITIVE);

    private final MaintenanceGuideRepository guides;
    private final ServiceCategoryRepository categories;
    private final SymptomClassifier classifier;
    private final FaqEngine faqEngine;
    private final QueryCleaner cleaner;

    /** Minimum similarity for a platform FAQ answer (0..1). The FAQ matcher is typo-proof, so 0.35 is safe. */
    private static final double FAQ_MIN = 0.35;
    /** Between FAQ_HINT and FAQ_MIN the bot is not sure: it shows its best guess as "I think you are asking ...". */
    private static final double FAQ_HINT = 0.25;
    /** The best FAQ question must score at least this many times the second best, or the bot asks which one is meant. */
    private static final double FAQ_CLEAR_WIN = 1.3;

    public KnowledgeBaseEngine(MaintenanceGuideRepository guides, ServiceCategoryRepository categories,
                               SymptomClassifier classifier, FaqEngine faqEngine, QueryCleaner cleaner) {
        this.guides = guides;
        this.categories = categories;
        this.classifier = classifier;
        this.faqEngine = faqEngine;
        this.cleaner = cleaner;
    }

    @Override
    public String name() {
        return "knowledge-base+ml";
    }

    /** Returns the guides that best match the text, best first. */
    public List<MaintenanceGuide> findRelevantGuides(String text, int limit) {
        text = cleaner.clean(text);
        String lower = " " + text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}\\u200d\\u200c ]", " ") + " ";
        Map<MaintenanceGuide, Integer> scores = new HashMap<>();
        for (MaintenanceGuide g : guides.findAll()) {
            int score = 0;
            if (g.getSymptoms() != null) {
                for (String raw : g.getSymptoms().split(",")) {
                    String phrase = raw.trim().toLowerCase(Locale.ROOT);
                    if (phrase.isEmpty()) continue;
                    if (lower.contains(" " + phrase + " ") || (phrase.length() > 5 && lower.contains(phrase))) {
                        score += phrase.contains(" ") ? 3 : 2;
                    }
                }
            }
            if (score > 0) {
                scores.put(g, score);
            }
        }
        List<MaintenanceGuide> result = new ArrayList<>(scores.entrySet().stream()
                .sorted(Map.Entry.<MaintenanceGuide, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList());
        // Our own trained model fills the remaining slots when exact phrase matching finds too little.
        if (result.size() < limit) {
            Set<String> have = result.stream().map(MaintenanceGuide::getSlug).collect(Collectors.toSet());
            for (MaintenanceGuide g : classifier.predict(text, limit)) {
                if (result.size() >= limit) break;
                if (have.add(g.getSlug())) result.add(g);
            }
        }
        return result;
    }

    @Override
    public AssistantReply chat(ChatContext ctx) {
        String lang = Lang.normalize(ctx.language());
        String message = ctx.message().trim();
        String vehicle = vehicleLabel(ctx, lang);

        // 0) Chit-chat (hi / hye / kohomada / thanks / bye / who are you / ok) - typo tolerant, never "couldn't match"
        Optional<SmallTalk.Intent> talk = SmallTalk.classify(message);
        if (talk.isPresent()) {
            String key = switch (talk.get()) {
                case GREETING -> "hello";
                case THANKS -> "thanks";
                case BYE -> "bye";
                case WHO -> "whoAmI";
                case ACK -> "ack";
            };
            String text = "hello".equals(key) ? Lang.t(lang, key, vehicle) : Lang.t(lang, key);
            return new AssistantReply(text, List.of(), List.of(), "LOW", name());
        }

        // 0a) "Give that in Sinhala" (oke sinhalem denna / tmail walin kiyanna / say that in english)
        Optional<String> switchTo = LanguageSwitch.requested(message);
        if (switchTo.isPresent()) {
            return switchLanguage(ctx, switchTo.get());
        }

        // 0b) "Can you speak Sinhala?" - answered before the symptom matching so it can't be mistaken for a vehicle problem
        if (message.length() < 60 && LANG_Q.matcher(message).matches() && LANG_ABILITY.matcher(message).matches()) {
            return new AssistantReply(langAbilityText(message, lang), List.of(), List.of(), "LOW", name());
        }

        // 1) Questions about the Vahana platform (accounts, services, inspections, selling, emergencies ...)
        Optional<FaqEngine.Match> faq = faqEngine.find(cleaner.clean(message), lang);
        if (faq.isPresent() && !faq.get().guide() && faq.get().score() >= FAQ_MIN && confident(faq.get())) {
            return faqReply(faq.get(), lang);
        }

        // 2) Vehicle problems: use the latest message plus the previous user message, so short follow-ups still match.
        String previous = ctx.history().stream().filter(h -> h.sender() == ChatSender.USER)
                .reduce((a, b) -> b).map(HistoryMessage::content).orElse("");
        List<MaintenanceGuide> matched = findRelevantGuides(message, 2);
        if (matched.isEmpty() && !previous.isBlank()) {
            matched = findRelevantGuides(previous + " " + message, 2);
        }

        // 3) Car-care topics that are only in the FAQ files (e.g. exhaust smoke, hybrid warning)
        if (matched.isEmpty() && faq.isPresent() && faq.get().guide() && faq.get().score() >= FAQ_MIN) {
            return faqReply(faq.get(), lang);
        }

        if (matched.isEmpty()) {
            if (message.length() < 80 && LANG_Q.matcher(message).matches()) {
                return new AssistantReply(langAbilityText(message, lang), List.of(), List.of(), "LOW", name());
            }
            if (asksAboutWeather(message)) {
                return new AssistantReply(weatherText(lang), List.of(), List.of(), "LOW", name());
            }
            if (faq.isPresent() && !faq.get().guide() && faq.get().score() >= FAQ_HINT) {
                // clear winner -> "I think you're asking ..." + its answer; two close candidates -> ask which one
                return confident(faq.get()) ? didYouMean(faq.get(), lang) : chooseOne(faq.get(), lang);
            }
            return new AssistantReply(Lang.t(lang, "noMatch"), List.of("repair-centre"), List.of(), "LOW", name());
        }

        StringBuilder sb = new StringBuilder();
        sb.append(Lang.t(lang, "hereIs", vehicle)).append("\n\n");
        appendGuide(sb, matched.get(0), true, lang);
        if (matched.size() > 1) {
            MaintenanceGuide second = matched.get(1);
            sb.append("\n**").append(Lang.t(lang, "also")).append(second.titleIn(lang)).append("**\n");
            lines(second.causesIn(lang)).stream().limit(2).forEach(l -> sb.append("- ").append(l).append('\n'));
        }

        String urgency = matched.stream().map(MaintenanceGuide::getUrgency).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).map(Enum::name).orElse("MEDIUM");
        if (Urgency.HIGH.name().equals(urgency)) {
            sb.append("\n").append(Lang.t(lang, "safety")).append("\n");
        }

        List<String> slugs = matched.stream().map(MaintenanceGuide::getRelatedCategorySlug)
                .filter(Objects::nonNull).distinct().toList();
        if (!slugs.isEmpty()) {
            Map<String, String> names = categories.findAll().stream()
                    .collect(Collectors.toMap(ServiceCategory::getSlug, c -> c.nameIn(lang), (a, b) -> a));
            sb.append("\n").append(Lang.t(lang, "next",
                    names.getOrDefault(slugs.get(0), Lang.t(lang, "repairCentres")).toLowerCase(Locale.ROOT)));
        }
        return new AssistantReply(sb.toString().trim(), slugs,
                matched.stream().map(MaintenanceGuide::getSlug).toList(), urgency, name());
    }

    /** Answers the person's last real question again, this time in the language they asked for. */
    private AssistantReply switchLanguage(ChatContext ctx, String target) {
        List<HistoryMessage> history = ctx.history();
        for (int i = history.size() - 1; i >= 0; i--) {
            HistoryMessage h = history.get(i);
            if (h.sender() != ChatSender.USER) continue;
            String earlier = h.content();
            boolean chitChat = SmallTalk.classify(earlier).isPresent() || LanguageSwitch.requested(earlier).isPresent()
                    || (LANG_Q.matcher(earlier).matches() && LANG_ABILITY.matcher(earlier).matches());
            if (chitChat) continue;
            AssistantReply r = chat(new ChatContext(ctx.vehicle(), history.subList(0, i), earlier, target));
            return new AssistantReply(Lang.t(target, "switchedTo") + "\n\n" + r.content(),
                    r.suggestedCategories(), r.matchedGuides(), r.urgency(), r.engine());
        }
        return new AssistantReply(Lang.t(target, "switchNone"), List.of(), List.of(), "LOW", name());
    }

    /** Talks about the one language the person asked about; if they named none or several, lists all three. */
    private static String langAbilityText(String message, String lang) {
        boolean si = ASKS_SINHALA.matcher(message).matches();
        boolean ta = ASKS_TAMIL.matcher(message).matches();
        boolean en = ASKS_ENGLISH.matcher(message).matches();
        if ((si ? 1 : 0) + (ta ? 1 : 0) + (en ? 1 : 0) != 1) return Lang.t(lang, "langAbility");
        return Lang.langAbility(lang, si ? Lang.SI : ta ? Lang.TA : Lang.EN);
    }

    /** "heta wahinawada", "will it rain", "weather eka" - also when typed without vowels ("heta wahinwd"). */
    private static final Pattern WEATHER_WORD = Pattern.compile("^(wa?hi?n\\p{L}*|wass\\p{L}*|rain\\p{L}*|weather|climate|mazhai|valimandalam)$");

    private static boolean asksAboutWeather(String message) {
        for (String w : message.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")) {
            if (!w.isEmpty() && WEATHER_WORD.matcher(w).matches()) return true;
        }
        return false;
    }

    private static String weatherText(String lang) {
        return switch (lang) {
            case Lang.SI -> "\u0D85\u0DB1\u0DDA \u0DC3\u0DB8\u0DCF\u0DC0\u0DD9\u0DB1\u0DCA\u0DB1, \u0DB8\u0DA7 \u0DAF\u0DD0\u0DB1\u0DCA \u0D9A\u0DCF\u0DBD\u0D9C\u0DD4\u0DAB\u0DBA (\u0DC0\u0DD0\u0DC3\u0DCA\u0DC3) \u0DB6\u0DBD\u0DB1\u0DCA\u0DB1 \u0DB6\u0DD0\u0DC4\u0DD0. \u1F64F \u0DC0\u0DD0\u0DC3\u0DCA\u0DC3\u0DDA \u0DC0\u0DCF\u0DC4\u0DB1\u0DBA \u0DB4\u0DAF\u0DC0\u0DB1\u0DC0\u0DCF \u0DB1\u0DB8\u0DCA:\n\n- \u0DC4\u0DD9\u0DB8\u0DD2\u0DB1\u0DCA \u0DB4\u0DAF\u0DC0\u0DB1\u0DCA\u0DB1, \u0D89\u0DC3\u0DCA\u0DC3\u0DBB\u0DC4 \u0DC0\u0DCF\u0DC4\u0DB1\u0DBA\u0DD9\u0DB1\u0DCA \u0DC0\u0DD0\u0DA9\u0DD2 \u0DB4\u0DBB\u0DAD\u0DBB\u0DBA\u0D9A\u0DCA \u0DAD\u0DD2\u0DBA\u0DCF\u0D9C\u0DB1\u0DCA\u0DB1.\n- Headlights \u0DAF\u0DCF\u0DB1\u0DCA\u0DB1, wipers \u0DC4\u0DDC\u0DB3\u0DA7 \u0DC0\u0DD0\u0DA9 \u0D9A\u0DBB\u0DB1\u0DC0\u0DAF \u0DB6\u0DBD\u0DB1\u0DCA\u0DB1.\n- Tyres \u0DC0\u0DBD \u0D87\u0DB9\u0DBB\u0DD2\u0DBD\u0DCF/\u0D87\u0DAB \u0DAD\u0DD2\u0DBA\u0DD9\u0DB1\u0DC0\u0DAF \u0DB6\u0DBD\u0DB1\u0DCA\u0DB1, \u0DC4\u0DAF\u0DD2\u0DC3\u0DD2\u0DBA\u0DD9\u0DB1\u0DCA brake \u0D9A\u0DBB\u0DB1\u0DCA\u0DB1 \u0D91\u0DB4\u0DCF.\n- \u0DC0\u0DAD\u0DD4\u0DBB \u0DB4\u0DD2\u0DBB\u0DD2\u0DBD\u0DCF \u0DAD\u0DD2\u0DBA\u0DD9\u0DB1 \u0DB4\u0DCF\u0DBB\u0DC0\u0DBD\u0DCA \u0DC0\u0DBD\u0DD2\u0DB1\u0DCA \u0DBA\u0DB1\u0DCA\u0DB1 \u0D91\u0DB4\u0DCF.\n\n\u0DC0\u0DCF\u0DC4\u0DB1 \u0DB4\u0DCA\u200D\u0DBB\u0DC1\u0DCA\u0DB1\u0DBA\u0D9A\u0DCA, Vahana \u0DC3\u0DDA\u0DC0\u0DCF, \u0DB1\u0DD0\u0DAD\u0DCA\u0DB1\u0DB8\u0DCA Vahana \u0DB7\u0DCF\u0DC0\u0DD2\u0DAD\u0DBA \u0D9C\u0DD0\u0DB1 \u0D85\u0DC4\u0DB1\u0DCA\u0DB1 \u0DB4\u0DD4\u0DC5\u0DD4\u0DC0\u0DB1\u0DCA.";
            case Lang.TA -> "\u0BAE\u0BA9\u0BCD\u0BA9\u0BBF\u0B95\u0BCD\u0B95\u0BB5\u0BC1\u0BAE\u0BCD, \u0B8E\u0BA9\u0BCD\u0BA9\u0BBE\u0BB2\u0BCD \u0B87\u0BAA\u0BCD\u0BAA\u0BCB\u0BA4\u0BC1 \u0BB5\u0BBE\u0BA9\u0BBF\u0BB2\u0BC8\u0BAF\u0BC8\u0BAA\u0BCD \u0BAA\u0BBE\u0BB0\u0BCD\u0B95\u0BCD\u0B95 \u0BAE\u0BC1\u0B9F\u0BBF\u0BAF\u0BBE\u0BA4\u0BC1. \u1F64F \u0BAE\u0BB4\u0BC8\u0BAF\u0BBF\u0BB2\u0BCD \u0BB5\u0BBE\u0B95\u0BA9\u0BAE\u0BCD \u0B93\u0B9F\u0BCD\u0B9F\u0BBF\u0BA9\u0BBE\u0BB2\u0BCD:\n\n- \u0BAE\u0BC6\u0BA4\u0BC1\u0BB5\u0BBE\u0B95 \u0B93\u0B9F\u0BCD\u0B9F\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD, \u0BAE\u0BC1\u0BA9\u0BCD\u0BA9\u0BBE\u0BB2\u0BCD \u0B89\u0BB3\u0BCD\u0BB3 \u0BB5\u0BBE\u0B95\u0BA9\u0BA4\u0BCD\u0BA4\u0BBF\u0B9F\u0BAE\u0BBF\u0BB0\u0BC1\u0BA8\u0BCD\u0BA4\u0BC1 \u0B85\u0BA4\u0BBF\u0B95 \u0B87\u0B9F\u0BC8\u0BB5\u0BC6\u0BB3\u0BBF \u0BB5\u0BC8\u0BAF\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD.\n- Headlights \u0BAA\u0BCB\u0B9F\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD, wipers \u0B9A\u0BB0\u0BBF\u0BAF\u0BBE\u0B95 \u0BB5\u0BC7\u0BB2\u0BC8 \u0B9A\u0BC6\u0BAF\u0BCD\u0B95\u0BBF\u0BB1\u0BA4\u0BBE \u0BAA\u0BBE\u0BB0\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD.\n- Tyres \u0BA4\u0BC7\u0BAF\u0BCD\u0BA8\u0BCD\u0BA4\u0BBF\u0BB0\u0BC1\u0B95\u0BCD\u0B95\u0BBF\u0BB1\u0BA4\u0BBE \u0BAA\u0BBE\u0BB0\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD, \u0BA4\u0BBF\u0B9F\u0BC0\u0BB0\u0BC6\u0BA9 brake \u0BAA\u0BCB\u0B9F\u0BBE\u0BA4\u0BC0\u0BB0\u0BCD\u0B95\u0BB3\u0BCD.\n- \u0BA4\u0BA3\u0BCD\u0BA3\u0BC0\u0BB0\u0BCD \u0BA4\u0BC7\u0B99\u0BCD\u0B95\u0BBF\u0BAF \u0B9A\u0BBE\u0BB2\u0BC8\u0B95\u0BB3\u0BC8\u0BA4\u0BCD \u0BA4\u0BB5\u0BBF\u0BB0\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD.\n\n\u0BB5\u0BBE\u0B95\u0BA9\u0BAA\u0BCD \u0BAA\u0BBF\u0BB0\u0B9A\u0BCD\u0B9A\u0BBF\u0BA9\u0BC8, Vahana \u0B9A\u0BC7\u0BB5\u0BC8\u0B95\u0BB3\u0BCD \u0B85\u0BB2\u0BCD\u0BB2\u0BA4\u0BC1 Vahana \u0BAA\u0BAF\u0BA9\u0BCD\u0BAA\u0BBE\u0B9F\u0BC1 \u0BAA\u0BB1\u0BCD\u0BB1\u0BBF\u0B95\u0BCD \u0B95\u0BC7\u0B9F\u0BCD\u0B95\u0BB2\u0BBE\u0BAE\u0BCD.";
            default -> "Sorry, I can't check the weather. \u1F64F If you're driving in the rain:\n\n- Slow down and keep a bigger gap to the vehicle in front.\n- Switch on your headlights and check that the wipers work well.\n- Check your tyres for wear and avoid sudden braking.\n- Stay away from flooded roads.\n\nYou can ask me about a vehicle problem, Vahana services or using Vahana.";
        };
    }

    /** True when the reply is the "I didn't get that" message (AiService can then hand the question to a language model). */
    public boolean isNoMatch(AssistantReply reply) {
        String c = reply.content();
        return c.equals(Lang.t(Lang.EN, "noMatch")) || c.equals(Lang.t(Lang.SI, "noMatch")) || c.equals(Lang.t(Lang.TA, "noMatch"));
    }

    /** The best FAQ entry must clearly beat the second best, otherwise the bot is guessing between two questions. */
    private static boolean confident(FaqEngine.Match m) {
        return m.score() >= FAQ_CLEAR_WIN * m.runnerUp();
    }

    /** Two questions fit about equally well: never guess, ask which one the person means. */
    private AssistantReply chooseOne(FaqEngine.Match m, String lang) {
        String intro = switch (lang) {
            case Lang.SI -> "\u0DB8\u0DA7 \u0DC4\u0DBB\u0DD2\u0DBA\u0DA7\u0DB8 \u0DAD\u0DDA\u0DBB\u0DD4\u0DAB\u0DDA \u0DB1\u0DD0\u0DC4\u0DD0. \u0D94\u0DBA\u0DCF \u0D85\u0DC4\u0DB1\u0DCA\u0DB1\u0DDA \u0DB8\u0DDA\u0DC0\u0DCF\u0DBA\u0DD2\u0DB1\u0DCA \u0D91\u0D9A\u0D9A\u0DCA\u0DAF?";
            case Lang.TA -> "\u0B8E\u0BA9\u0B95\u0BCD\u0B95\u0BC1 \u0B9A\u0BB0\u0BBF\u0BAF\u0BBE\u0B95\u0BAA\u0BCD \u0BAA\u0BC1\u0BB0\u0BBF\u0BAF\u0BB5\u0BBF\u0BB2\u0BCD\u0BB2\u0BC8. \u0BA8\u0BC0\u0B99\u0BCD\u0B95\u0BB3\u0BCD \u0B95\u0BC7\u0B9F\u0BCD\u0BAA\u0BA4\u0BC1 \u0B87\u0BB5\u0BB1\u0BCD\u0BB1\u0BBF\u0BB2\u0BCD \u0B92\u0BA9\u0BCD\u0BB1\u0BBE?";
            default -> "I'm not sure which one you mean. Is it one of these?";
        };
        String outro = switch (lang) {
            case Lang.SI -> "\u0D94\u0DBA\u0DCF \u0D85\u0DC4\u0DB1\u0DCA\u0DB1\u0DDA \u0D9A\u0DD4\u0DB8\u0D9A\u0DCA\u0DAF \u0D9A\u0DD2\u0DBA\u0DBD\u0DCF \u0DA7\u0DBA\u0DD2\u0DB4\u0DCA \u0D9A\u0DBB\u0DB1\u0DCA\u0DB1, \u0DB1\u0DD0\u0DAD\u0DCA\u0DB1\u0DB8\u0DCA \u0DAD\u0DC0 \u0DA7\u0DD2\u0D9A\u0D9A\u0DCA \u0DC0\u0DD2\u0DC3\u0DCA\u0DAD\u0DBB \u0D9A\u0DBB\u0DB1\u0DCA\u0DB1.";
            case Lang.TA -> "\u0B8E\u0BA4\u0BC1 \u0B8E\u0BA9\u0BCD\u0BB1\u0BC1 \u0BA4\u0B9F\u0BCD\u0B9F\u0B9A\u0BCD\u0B9A\u0BC1 \u0B9A\u0BC6\u0BAF\u0BCD\u0BAF\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD, \u0B85\u0BB2\u0BCD\u0BB2\u0BA4\u0BC1 \u0B87\u0BA9\u0BCD\u0BA9\u0BC1\u0BAE\u0BCD \u0B95\u0BCA\u0B9E\u0BCD\u0B9A\u0BAE\u0BCD \u0BB5\u0BBF\u0BB5\u0BB0\u0BAE\u0BBE\u0B95\u0B9A\u0BCD \u0B9A\u0BCA\u0BB2\u0BCD\u0BB2\u0BC1\u0B99\u0BCD\u0B95\u0BB3\u0BCD.";
            default -> "Tap or type the one you mean, or tell me a bit more.";
        };
        StringBuilder sb = new StringBuilder(intro).append("\n\n- **").append(m.title()).append("**");
        if (m.runnerUpTitle() != null) sb.append("\n- **").append(m.runnerUpTitle()).append("**");
        sb.append("\n\n").append(outro);
        return new AssistantReply(sb.toString(), List.of(), List.of(), "LOW", name());
    }

    /** Not sure enough to answer straight away: say what the bot thinks was asked, then give that answer. */
    private AssistantReply didYouMean(FaqEngine.Match m, String lang) {
        String intro = switch (lang) {
            case Lang.SI -> "\u0DB8\u0DA7 \u0DC4\u0DBB\u0DD2\u0DBA\u0DA7\u0DB8 \u0DC0\u0DD2\u0DC1\u0DCA\u0DC0\u0DCF\u0DC3 \u0DB1\u0DD0\u0DC4\u0DD0, \u0D92\u0DAD\u0DCA \u0D94\u0DBA\u0DCF \u0D85\u0DC4\u0DB1\u0DCA\u0DB1\u0DDA \u0DB8\u0DDA\u0D9A \u0DC0\u0DD9\u0DB1\u0DCA\u0DB1 \u0D87\u0DAD: ";
            case Lang.TA -> "\u0B8E\u0BA9\u0B95\u0BCD\u0B95\u0BC1 \u0BAE\u0BC1\u0BB4\u0BC1\u0BAE\u0BC8\u0BAF\u0BBE\u0B95\u0BA4\u0BCD \u0BA4\u0BC6\u0BB0\u0BBF\u0BAF\u0BB5\u0BBF\u0BB2\u0BCD\u0BB2\u0BC8, \u0B86\u0BA9\u0BBE\u0BB2\u0BCD \u0BA8\u0BC0\u0B99\u0BCD\u0B95\u0BB3\u0BCD \u0B95\u0BC7\u0B9F\u0BCD\u0BAA\u0BA4\u0BC1 \u0B87\u0BA4\u0BC1\u0BB5\u0BBE\u0B95 \u0B87\u0BB0\u0BC1\u0B95\u0BCD\u0B95\u0BB2\u0BBE\u0BAE\u0BCD: ";
            default -> "I'm not completely sure, but I think you're asking: ";
        };
        AssistantReply r = faqReply(m, lang);
        return new AssistantReply(intro + "**" + m.title() + "**\n\n" + r.content(), r.suggestedCategories(),
                r.matchedGuides(), r.urgency(), r.engine());
    }

    private AssistantReply faqReply(FaqEngine.Match m, String lang) {
        String text = m.answer();
        if (!m.inLanguage() && !Lang.EN.equals(lang)) {
            text = text + "\n\n" + Lang.t(lang, "faqEnglishOnly");
        }
        return new AssistantReply(text, List.of(), List.of(), m.urgency(), name());
    }

    private static String vehicleLabel(ChatContext ctx, String lang) {
        if (ctx.vehicle() == null) return Lang.t(lang, "yourVehicle");
        String d = ctx.vehicle().describe();
        return "your vehicle".equals(d) ? Lang.t(lang, "yourVehicle") : d;
    }

    private void appendGuide(StringBuilder sb, MaintenanceGuide g, boolean full, String lang) {
        sb.append("**").append(g.titleIn(lang)).append("**\n");
        List<String> causes = lines(g.causesIn(lang));
        if (!causes.isEmpty()) {
            sb.append(Lang.t(lang, "causes")).append("\n");
            causes.forEach(l -> sb.append("- ").append(l).append('\n'));
        }
        List<String> actions = lines(g.actionsIn(lang));
        if (full && !actions.isEmpty()) {
            sb.append("\n").append(Lang.t(lang, "doNow")).append("\n");
            actions.forEach(l -> sb.append("- ").append(l).append('\n'));
        }
        if (g.getCostMinLkr() != null && g.getCostMaxLkr() != null) {
            sb.append("\n").append(Lang.t(lang, "cost", money(g.getCostMinLkr()), money(g.getCostMaxLkr()))).append("\n");
        }
    }

    @Override
    public ReportDraft draftInspectionReport(ReportContext ctx) {
        ReportScore score = ReportScoring.score(ctx.checklist());
        String vehicle = ctx.vehicle() == null ? "The vehicle" : ctx.vehicle().describe();

        Map<String, List<ChecklistEntry>> bySection = new LinkedHashMap<>();
        for (ChecklistEntry e : ctx.checklist()) {
            bySection.computeIfAbsent(e.getSection(), k -> new ArrayList<>()).add(e);
        }
        List<String> strong = new ArrayList<>();
        List<ChecklistEntry> attention = new ArrayList<>();
        List<ChecklistEntry> repair = new ArrayList<>();
        bySection.forEach((section, entries) -> {
            boolean anyChecked = entries.stream().anyMatch(e -> e.getRating() != ConditionRating.NOT_CHECKED);
            boolean allGood = entries.stream().allMatch(e -> e.getRating() == ConditionRating.GOOD
                    || e.getRating() == ConditionRating.NOT_CHECKED);
            if (anyChecked && allGood) strong.add(section.toLowerCase(Locale.ROOT));
            entries.stream().filter(e -> e.getRating() == ConditionRating.FAIR).forEach(attention::add);
            entries.stream().filter(e -> e.getRating() == ConditionRating.POOR).forEach(repair::add);
        });

        StringBuilder summary = new StringBuilder();
        summary.append(vehicle);
        if (ctx.odometerKm() != null) {
            summary.append(" (odometer ").append(money(ctx.odometerKm())).append(" km)");
        }
        summary.append(" was checked on ").append(score.checked()).append(" points: ")
                .append(score.good()).append(" good, ").append(score.fair()).append(" need attention and ")
                .append(score.poor()).append(" need repair. Overall condition score: ").append(score.score())
                .append("/100");
        if (score.condition() != null) {
            summary.append(" (").append(score.condition().name().toLowerCase(Locale.ROOT)).append(")");
        }
        summary.append(".\n\n");
        if (!strong.isEmpty()) {
            summary.append("No problems were found in: ").append(String.join(", ", strong)).append(".\n");
        }
        if (!repair.isEmpty()) {
            summary.append("Items needing repair: ").append(describe(repair)).append(".\n");
        }
        if (!attention.isEmpty()) {
            summary.append("Items to monitor: ").append(describe(attention)).append(".\n");
        }
        if (ctx.findings() != null && !ctx.findings().isBlank()) {
            summary.append("\nInspector observations: ").append(ctx.findings().trim());
        }

        StringBuilder rec = new StringBuilder();
        for (ChecklistEntry e : repair) {
            rec.append("- Repair or replace: ").append(e.getItem()).append(" (").append(e.getSection()).append(")");
            if (e.getNote() != null && !e.getNote().isBlank()) rec.append(" – ").append(e.getNote().trim());
            rec.append(".\n");
        }
        for (ChecklistEntry e : attention) {
            rec.append("- Monitor and service at the next maintenance: ").append(e.getItem())
                    .append(" (").append(e.getSection()).append(").\n");
        }
        if (repair.isEmpty() && attention.isEmpty()) {
            rec.append("- No immediate repairs identified. Continue regular servicing as per the manufacturer schedule.\n");
        }
        rec.append("- Verify the service history and registration documents before purchase.\n");
        return new ReportDraft(summary.toString().trim(), rec.toString().trim(), name());
    }

    private static String describe(List<ChecklistEntry> entries) {
        return entries.stream().map(e -> e.getItem().toLowerCase(Locale.ROOT)
                        + (e.getNote() != null && !e.getNote().isBlank() ? " (" + e.getNote().trim() + ")" : ""))
                .collect(Collectors.joining("; "));
    }

    static List<String> lines(String text) {
        if (text == null) return List.of();
        return Arrays.stream(text.split("\n")).map(String::trim).map(s -> s.startsWith("- ") ? s.substring(2) : s)
                .filter(s -> !s.isEmpty()).toList();
    }

    private static String money(int value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }
}