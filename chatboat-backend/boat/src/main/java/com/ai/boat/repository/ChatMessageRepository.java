package com.ai.boat.repository;

import com.ai.boat.entity.ChatMessage;
import com.ai.boat.entity.ChatSender;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    long countBySessionUserIdAndSenderAndCreatedAtAfter(Long userId, ChatSender sender, LocalDateTime after);
}
