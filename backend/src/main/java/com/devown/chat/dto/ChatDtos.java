package com.devown.chat.dto;

import com.devown.chat.model.ConversationStatus;
import com.devown.chat.model.ConversationType;
import com.devown.user.dto.PersonDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record StartConversationRequest(@NotBlank String userId, @NotBlank @Size(max = 2000) String content) {
    }

    public record MessageRequest(@NotBlank @Size(max = 2000) String content) {
    }

    /** Mensaje enviado por WebSocket a /app/chat.send. */
    public record SocketMessage(String conversationId, String content) {
    }

    public record SocketError(String code, String message) {
    }

    public record MessageDto(String id, String conversationId, PersonDto sender, String content, Instant createdAt) {
    }

    public record ConversationDto(String id, ConversationType type, ConversationStatus status, String title,
                                  PersonDto other, String projectId, String lastMessage, Instant lastMessageAt,
                                  boolean unread, boolean canRespond, boolean canSend) {
    }
}
