package com.ai.boat.dto;

import com.ai.boat.entity.ChatSender;

import com.ai.boat.dto.ChecklistEntry;
import com.ai.boat.entity.OverallCondition;

import java.util.List;

/** Plain data objects passed into and out of the AI engines. */
public final class AiModels {

    private AiModels() {
    }

    public record VehicleInfo(String make, String model, Integer year, Integer mileageKm, String fuelType) {

        public String describe() {
            StringBuilder sb = new StringBuilder();
            if (year != null) sb.append(year).append(' ');
            if (make != null && !make.isBlank()) sb.append(make).append(' ');
            if (model != null && !model.isBlank()) sb.append(model);
            String s = sb.toString().trim();
            return s.isEmpty() ? "your vehicle" : s;
        }
    }

    public record HistoryMessage(ChatSender sender, String content) {
    }

    public record ChatContext(VehicleInfo vehicle, List<HistoryMessage> history, String message, String language) {

    }

    public record AssistantReply(String content, List<String> suggestedCategories, List<String> matchedGuides,
                                 String urgency, String engine) {
    }

    public record ReportContext(VehicleInfo vehicle, Integer odometerKm, List<ChecklistEntry> checklist, String findings) {
    }

    public record ReportDraft(String summary, String recommendations, String engine) {
    }

    public record ReportScore(int score, OverallCondition condition, int good, int fair, int poor, int checked) {
    }
}
