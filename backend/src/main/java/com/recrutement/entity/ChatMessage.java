package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "chat_messages")
@Getter @Setter @NoArgsConstructor
public class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "conversation_id") private ChatConversation conversation;
    @Column(nullable = false, columnDefinition = "TEXT") private String content;
    @Column(nullable = false, length = 20) private String messageType;
    @Column(nullable = false, length = 20) private String mode;
    @Column(nullable = false, columnDefinition = "TEXT") private String sources = "[]";
    @Column(nullable = false, updatable = false) private Instant createdAt = Instant.now();
}

