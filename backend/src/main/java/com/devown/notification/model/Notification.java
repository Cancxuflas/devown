package com.devown.notification.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Aviso para un usuario. Se elimina a los 90 días (índice TTL). */
@Document("notifications")
@CompoundIndex(name = "user_date", def = "{'userId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    private String id;
    private String userId;
    private NotificationType type;
    private String text;

    /** Ruta de la aplicación que se abre al pulsar el aviso. */
    private String link;
    private boolean read;

    @CreatedDate
    @Indexed(expireAfter = "90d")
    private Instant createdAt;
}
