package com.ai.boat.dto;

import com.ai.boat.entity.ChatSender;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class AssistantDtos {

    private AssistantDtos() {
    }

    public record StartSessionRequest(@Size(max = 60) String vehicleMake,
                                      @Size(max = 80) String vehicleModel,
                                      @Min(value = 1950, message = "Enter a valid year") @Max(value = 2100, message = "Enter a valid year") Integer vehicleYear,
                                      @Min(value = 0, message = "Mileage cannot be negative") @Max(value = 2000000) Integer mileageKm,
                                      @Size(max = 20) String fuelType) {
    }

    public record SendMessageRequest(@NotBlank(message = "Type a message first") @Size(max = 1000, message = "Keep the message under 1000 characters") String message, String language) {

    }

    public record CategoryLink(String slug, String name) {
    }

    public record GuideLink(String slug, String title) {
    }

    public record MessageResponse(Long id, ChatSender sender, String content, List<CategoryLink> suggestedCategories,
                                  List<GuideLink> matchedGuides, String urgency, String engine,
                                  LocalDateTime createdAt) {
    }

    public record SessionSummary(Long id, String title, String vehicle, int messageCount, LocalDateTime updatedAt) {
    }

    public record SessionResponse(Long id, String title, String vehicleMake, String vehicleModel, Integer vehicleYear,
                                  Integer mileageKm, String fuelType, List<MessageResponse> messages,
                                  String disclaimer, String engine) {
    }

    public record ExchangeResponse(MessageResponse userMessage, MessageResponse reply) {
    }
}
