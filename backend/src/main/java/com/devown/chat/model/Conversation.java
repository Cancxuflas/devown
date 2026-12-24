package com.devown.chat.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Document("conversations")
@CompoundIndex(name = "participant_date", def = "{'participantIds': 1, 'lastMessageAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Conversation {

    @Id
    private String id;

    /** Evita duplicados: "idA:idB" en las privadas y "project:id" en las de equipo. */
    @Indexed(unique = true)
    private String key;
    private ConversationType type;
    private ConversationStatus status;
    private String projectId;
    private String title;
    private List<String> participantIds = new ArrayList<>();
    private String requestedBy;
    private String lastMessage;
    private String lastSenderId;
    private Instant lastMessageAt;

    /** Última lectura de cada participante. */
    private Map<String, Instant> readAt = new HashMap<>();
}
