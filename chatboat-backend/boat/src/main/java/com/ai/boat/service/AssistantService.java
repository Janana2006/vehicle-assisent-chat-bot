package com.ai.boat.service;

import com.ai.boat.entity.ChatMessage;
import com.ai.boat.entity.ChatSession;
import com.ai.boat.entity.ChatSender;
import com.ai.boat.repository.ChatMessageRepository;
import com.ai.boat.repository.ChatSessionRepository;
import com.ai.boat.service.engine.LanguageSwitch;

import com.ai.boat.dto.AiModels.*;
import com.ai.boat.dto.AssistantDtos.*;
import com.ai.boat.exception.ApiException;
import com.ai.boat.util.Lang;
import com.ai.boat.util.TimeUtil;
import com.ai.boat.entity.MaintenanceGuide;
import com.ai.boat.repository.MaintenanceGuideRepository;
import com.ai.boat.entity.ServiceCategory;
import com.ai.boat.repository.ServiceCategoryRepository;
import com.ai.boat.entity.User;
import com.ai.boat.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** AI maintenance chatbot: sessions, messages and history. */
@Service
@Transactional
public class AssistantService {

    private static final int MAX_MESSAGES_PER_HOUR = 60;

    private final ChatSessionRepository sessions;
    private final ChatMessageRepository messages;
    private final UserRepository users;
    private final AiService ai;
    private final AiSafetyPolicy policy;
    private final ServiceCategoryRepository categories;
    private final MaintenanceGuideRepository guides;

    public AssistantService(ChatSessionRepository sessions, ChatMessageRepository messages, UserRepository users,
                            AiService ai, AiSafetyPolicy policy, ServiceCategoryRepository categories,
                            MaintenanceGuideRepository guides) {
        this.sessions = sessions;
        this.messages = messages;
        this.users = users;
        this.ai = ai;
        this.policy = policy;
        this.categories = categories;
        this.guides = guides;
    }

    @Transactional(readOnly = true)
    public List<SessionSummary> list(Long userId) {
        return sessions.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(s -> new SessionSummary(s.getId(), s.getTitle(), vehicleOf(s).describe(), s.getMessages().size(),
                        s.getUpdatedAt()))
                .toList();
    }

    public SessionResponse start(Long userId, StartSessionRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account"));
        ChatSession s = new ChatSession();
        s.setUser(user);
        s.setVehicleMake(trim(req.vehicleMake()));
        s.setVehicleModel(trim(req.vehicleModel()));
        s.setVehicleYear(req.vehicleYear());
        s.setMileageKm(req.mileageKm());
        s.setFuelType(trim(req.fuelType()));
        s.setTitle("New conversation");
        sessions.save(s);
        return toResponse(s);
    }

    @Transactional(readOnly = true)
    public SessionResponse get(Long userId, Long sessionId) {
        return toResponse(own(userId, sessionId));
    }

    public ExchangeResponse send(Long userId, Long sessionId, SendMessageRequest req) {
        ChatSession s = own(userId, sessionId);
        String text = policy.validateUserMessage(req.message());
        long recent = messages.countBySessionUserIdAndSenderAndCreatedAtAfter(userId, ChatSender.USER,
                TimeUtil.now().minusHours(1));
        if (recent >= MAX_MESSAGES_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "You've reached the hourly message limit. Try again later.");
        }

        List<HistoryMessage> history = s.getMessages().stream()
                .map(m -> new HistoryMessage(m.getSender(), m.getContent())).toList();

        ChatMessage userMsg = new ChatMessage();
        userMsg.setSession(s);
        userMsg.setSender(ChatSender.USER);
        userMsg.setContent(text);
        String lang = resolveLanguage(text, req.language(), history);
        userMsg.setLanguage(lang);
        s.getMessages().add(userMsg);

        AssistantReply reply = ai.chat(new ChatContext(vehicleOf(s), history, text, lang));
        ChatMessage botMsg = new ChatMessage();
        botMsg.setSession(s);
        botMsg.setSender(ChatSender.ASSISTANT);
        botMsg.setContent(reply.content());
        botMsg.setSuggestedCategories(String.join(",", reply.suggestedCategories()));
        botMsg.setMatchedGuides(String.join(",", reply.matchedGuides()));
        botMsg.setUrgency(reply.urgency());
        botMsg.setEngine(reply.engine());
        botMsg.setLanguage(lang);
        s.getMessages().add(botMsg);

        if (history.isEmpty()) {
            s.setTitle(text.length() > 60 ? text.substring(0, 57) + "..." : text);
        }
        s.touch();
        sessions.saveAndFlush(s);
        Lookup lookup = lookup();
        return new ExchangeResponse(toMessage(userMsg, lookup), toMessage(botMsg, lookup));
    }

    /**
     * Which language to answer in: an explicit request ("sinhalen denna") wins, then the script / Singlish the person
     * typed, then - if the UI is left on English - the language they asked for earlier, then the UI language.
     */
    private static String resolveLanguage(String text, String selected, List<HistoryMessage> history) {
        Optional<String> asked = LanguageSwitch.requested(text);
        if (asked.isPresent()) return asked.get();
        String clue = Lang.detect(text);
        if (clue == null) clue = Lang.detectRomanized(text);
        if (clue != null) return clue;
        if (Lang.EN.equals(Lang.normalize(selected))) {
            for (int i = history.size() - 1; i >= 0; i--) {
                HistoryMessage h = history.get(i);
                if (h.sender() != ChatSender.USER) continue;
                Optional<String> earlier = LanguageSwitch.requested(h.content());
                if (earlier.isPresent()) return earlier.get();
            }
        }
        return Lang.normalize(selected);
    }

    public void delete(Long userId, Long sessionId) {
        sessions.delete(own(userId, sessionId));
    }

    private ChatSession own(Long userId, Long sessionId) {
        ChatSession s = sessions.findById(sessionId).orElseThrow(() -> ApiException.notFound("Conversation"));
        if (!s.getUser().getId().equals(userId)) {
            throw ApiException.notFound("Conversation");
        }
        return s;
    }

    private SessionResponse toResponse(ChatSession s) {
        Lookup lookup = lookup();
        return new SessionResponse(s.getId(), s.getTitle(), s.getVehicleMake(), s.getVehicleModel(), s.getVehicleYear(),
                s.getMileageKm(), s.getFuelType(), s.getMessages().stream().map(m -> toMessage(m, lookup)).toList(),
                AiSafetyPolicy.CHAT_DISCLAIMER, ai.activeEngine());
    }

    private record Lookup(Map<String, ServiceCategory> categories, Map<String, MaintenanceGuide> guides) {
    }

    private Lookup lookup() {
        return new Lookup(
                categories.findAll().stream().collect(Collectors.toMap(ServiceCategory::getSlug, c -> c, (a, b) -> a)),
                guides.findAll().stream().collect(Collectors.toMap(MaintenanceGuide::getSlug, g -> g, (a, b) -> a)));
    }

    private MessageResponse toMessage(ChatMessage m, Lookup lookup) {
        String lang = Lang.normalize(m.getLanguage());
        List<CategoryLink> cats = split(m.getSuggestedCategories()).stream()
                .filter(lookup.categories()::containsKey)
                .map(slug -> new CategoryLink(slug, lookup.categories().get(slug).nameIn(lang))).toList();
        List<GuideLink> gs = split(m.getMatchedGuides()).stream()
                .filter(lookup.guides()::containsKey)
                .map(slug -> new GuideLink(slug, lookup.guides().get(slug).titleIn(lang))).toList();
        return new MessageResponse(m.getId(), m.getSender(), m.getContent(), cats, gs, m.getUrgency(), m.getEngine(),
                m.getCreatedAt());
    }

    private static List<String> split(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    private static VehicleInfo vehicleOf(ChatSession s) {
        return new VehicleInfo(s.getVehicleMake(), s.getVehicleModel(), s.getVehicleYear(), s.getMileageKm(), s.getFuelType());
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}