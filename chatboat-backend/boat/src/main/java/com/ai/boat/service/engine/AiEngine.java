package com.ai.boat.service.engine;

import com.ai.boat.dto.AiModels.AssistantReply;
import com.ai.boat.dto.AiModels.ChatContext;
import com.ai.boat.dto.AiModels.ReportContext;
import com.ai.boat.dto.AiModels.ReportDraft;

/**
 * Common contract for every AI implementation.
 * Add a new engine (e.g. a fine-tuned model or a cloud API) by implementing this interface.
 */
public interface AiEngine {

    String name();

    AssistantReply chat(ChatContext context);

    ReportDraft draftInspectionReport(ReportContext context);
}
