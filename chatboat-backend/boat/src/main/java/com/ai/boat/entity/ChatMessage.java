package com.ai.boat.entity;

import com.ai.boat.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "chat_messages")
public class ChatMessage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ChatSession session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatSender sender;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(length = 5)
    private String language;



    @Column(length = 300)
    private String suggestedCategories;

    @Column(length = 600)
    private String matchedGuides;

    @Column(length = 20)
    private String urgency;

    @Column(length = 60)
    private String engine;

    public ChatSession getSession() { return session; }
    public void setSession(ChatSession session) { this.session = session; }
    public ChatSender getSender() { return sender; }
    public void setSender(ChatSender sender) { this.sender = sender; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getSuggestedCategories() { return suggestedCategories; }
    public void setSuggestedCategories(String suggestedCategories) { this.suggestedCategories = suggestedCategories; }
    public String getMatchedGuides() { return matchedGuides; }
    public void setMatchedGuides(String matchedGuides) { this.matchedGuides = matchedGuides; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public String getEngine() { return engine; }
    public void setEngine(String engine) { this.engine = engine; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
}
