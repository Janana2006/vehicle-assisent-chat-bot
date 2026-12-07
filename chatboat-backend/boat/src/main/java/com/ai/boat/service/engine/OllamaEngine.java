package com.ai.boat.service.engine;

import com.ai.boat.entity.ChatSender;

import com.ai.boat.dto.AiModels.*;
import com.ai.boat.entity.MaintenanceGuide;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.*;

/**
 * Uses an open-source model running locally with Ollama (free, no API key).
 *   1. Install Ollama from https://ollama.com
 *   2. Run:  ollama pull llama3.2:3b
 *   3. Set app.ai.provider=ollama in application.properties
 * Retrieval-augmented: matching guides from our own knowledge base are sent with the prompt.
 * If Ollama is not running, AiService automatically falls back to the knowledge-base engine.
 */
@Component
public class OllamaEngine implements AiEngine {

    private static final Logger log = LoggerFactory.getLogger(OllamaEngine.class);

    private final KnowledgeBaseEngine knowledgeBase;
    private final RestClient client;
    private final String model;

    public OllamaEngine(KnowledgeBaseEngine knowledgeBase,
                        @Value("${app.ai.ollama.url:http://localhost:11434}") String url,
                        @Value("${app.ai.ollama.model:llama3.2:3b}") String model,
                        @Value("${app.ai.ollama.timeout-seconds:60}") int timeoutSeconds) {
        this.knowledgeBase = knowledgeBase;
        this.model = model;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(timeoutSeconds * 1000);
        this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    @Override
    public String name() {
        return "ollama:" + model;
    }

    @Override
    public AssistantReply chat(ChatContext ctx) {
        List<MaintenanceGuide> refs = knowledgeBase.findRelevantGuides(ctx.message(), 3);
        StringBuilder system = new StringBuilder();
        system.append("You are the vehicle maintenance assistant of a Sri Lankan vehicle services platform. ")
                .append("Give short, practical, preliminary guidance about vehicle problems. ")
                .append("Never claim a confirmed diagnosis. Recommend a qualified mechanic or inspection when needed. ")
                .append("If the problem can affect safety (brakes, steering, overheating, smoke, fuel smell), say so clearly. ")
                .append("Use Sri Lankan Rupees (LKR) for costs and only quote costs given in the reference notes. ")
                .append("Only answer vehicle-related questions. Use short paragraphs and '-' bullet points.\n");
        if (ctx.vehicle() != null) {
            VehicleInfo v = ctx.vehicle();
            system.append("Vehicle: ").append(v.describe());
            if (v.mileageKm() != null) system.append(", ").append(v.mileageKm()).append(" km");
            if (v.fuelType() != null) system.append(", ").append(v.fuelType());
            system.append(".\n");
        }
        if (!refs.isEmpty()) {
            system.append("\nReference notes from our knowledge base:\n");
            for (MaintenanceGuide g : refs) {
                system.append("* ").append(g.getTitle()).append(": ").append(g.getSummary())
                        .append(" Causes: ").append(String.join("; ", KnowledgeBaseEngine.lines(g.getPossibleCauses())));
                if (g.getCostMinLkr() != null && g.getCostMaxLkr() != null) {
                    system.append(" Typical cost LKR ").append(g.getCostMinLkr()).append("-").append(g.getCostMaxLkr());
                }
                system.append('\n');
            }
        }
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", system.toString()));
        ctx.history().stream().skip(Math.max(0, ctx.history().size() - 8)).forEach(h ->
                messages.add(Map.of("role", h.sender() == ChatSender.USER ? "user" : "assistant", "content", h.content())));
        messages.add(Map.of("role", "user", "content", ctx.message()));

        String content = call(messages);
        AssistantReply kb = knowledgeBase.chat(ctx); // deterministic metadata (categories, urgency)
        return new AssistantReply(content, kb.suggestedCategories(), kb.matchedGuides(), kb.urgency(), name());
    }

    @Override
    public ReportDraft draftInspectionReport(ReportContext ctx) {
        ReportDraft base = knowledgeBase.draftInspectionReport(ctx);
        String prompt = "Rewrite the following vehicle inspection notes as a clear, professional report for a car buyer. "
                + "Do not add any fault that is not listed. Do not certify the vehicle as safe. "
                + "Reply in exactly two parts, starting with the lines 'SUMMARY:' and 'RECOMMENDATIONS:' "
                + "(recommendations as '-' bullet points).\n\nNotes:\n" + base.summary()
                + "\n\nDraft recommendations:\n" + base.recommendations();
        String text = call(List.of(Map.of("role", "user", "content", prompt)));
        int r = text.toUpperCase(Locale.ROOT).indexOf("RECOMMENDATIONS:");
        if (r < 0) {
            return new ReportDraft(text.replaceFirst("(?i)^SUMMARY:\\s*", ""), base.recommendations(), name());
        }
        String summary = text.substring(0, r).replaceFirst("(?i)^\\s*SUMMARY:\\s*", "").trim();
        String recs = text.substring(r + "RECOMMENDATIONS:".length()).trim();
        return new ReportDraft(summary, recs, name());
    }

    @SuppressWarnings("unchecked")
    private String call(List<Map<String, String>> messages) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("stream", false);
        body.put("options", Map.of("temperature", 0.3));
        Map<String, Object> response = client.post().uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        if (response == null || !(response.get("message") instanceof Map<?, ?> msg) || msg.get("content") == null) {
            log.warn("Ollama returned an empty response");
            throw new IllegalStateException("Empty response from Ollama");
        }
        return String.valueOf(msg.get("content")).trim();
    }
}
