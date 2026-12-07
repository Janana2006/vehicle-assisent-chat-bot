package com.ai.boat.service;

import com.ai.boat.service.engine.KnowledgeBaseEngine;
import com.ai.boat.service.engine.OllamaEngine;

import com.ai.boat.dto.AiModels.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Chooses the configured AI engine and falls back to the built-in one if it fails. */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final KnowledgeBaseEngine knowledgeBase;
    private final OllamaEngine ollama;
    private final AiSafetyPolicy policy;
    private final String provider;
    private final boolean llmFallback;

    public AiService(KnowledgeBaseEngine knowledgeBase, OllamaEngine ollama, AiSafetyPolicy policy,
                     @Value("${app.ai.provider:rule-based}") String provider,
                     @Value("${app.ai.llm-fallback:false}") boolean llmFallback) {
        this.knowledgeBase = knowledgeBase;
        this.ollama = ollama;
        this.policy = policy;
        this.provider = provider;
        this.llmFallback = llmFallback;
    }

    public AssistantReply chat(ChatContext ctx) {
        AssistantReply reply;
        if ("ollama".equalsIgnoreCase(provider)) {
            try {
                reply = ollama.chat(ctx);
            } catch (Exception e) {
                log.warn("Ollama unavailable ({}), using knowledge-base engine", e.getMessage());
                reply = knowledgeBase.chat(ctx);
            }
        } else {
            reply = knowledgeBase.chat(ctx);
            // Optional: the built-in engine did not understand -> let the local language model (Ollama) try
            if (llmFallback && knowledgeBase.isNoMatch(reply)) {
                try {
                    reply = ollama.chat(ctx);
                } catch (Exception e) {
                    log.warn("Ollama fallback unavailable ({}), keeping the built-in answer", e.getMessage());
                }
            }
        }
        return new AssistantReply(policy.sanitizeOutput(reply.content()), reply.suggestedCategories(),
                reply.matchedGuides(), reply.urgency(), reply.engine());
    }

    public ReportDraft draftReport(ReportContext ctx) {
        ReportDraft draft;
        if ("ollama".equalsIgnoreCase(provider)) {
            try {
                draft = ollama.draftInspectionReport(ctx);
            } catch (Exception e) {
                log.warn("Ollama unavailable ({}), using knowledge-base engine", e.getMessage());
                draft = knowledgeBase.draftInspectionReport(ctx);
            }
        } else {
            draft = knowledgeBase.draftInspectionReport(ctx);
        }
        return new ReportDraft(policy.sanitizeOutput(draft.summary()), policy.sanitizeOutput(draft.recommendations()),
                draft.engine());
    }

    public String activeEngine() {
        return "ollama".equalsIgnoreCase(provider) ? ollama.name() : knowledgeBase.name();
    }
}