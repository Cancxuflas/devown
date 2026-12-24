package com.devown.chat.model;

import com.devown.post.model.ModerationStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("messages")
@CompoundIndex(name = "conversation_date", def = "{'conversationId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Message {

    @Id
    private String id;
    private String conversationId;
    private String senderId;
    private String content;
    private ModerationStatus status = ModerationStatus.VISIBLE;

    @CreatedDate
    private Instant createdAt;
}
