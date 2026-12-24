package com.devown.audit.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Cambio relevante o de seguridad. Se conserva un año (índice TTL). */
@Document("auditLogs")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {

    @Id
    private String id;
    private String actorId;
    private String action;
    private String targetId;

    @Indexed(sparse = true)
    private String projectId;

    /** Texto legible. No debe contener importes ni datos privados. */
    private String detail;

    @CreatedDate
    @Indexed(expireAfter = "365d")
    private Instant createdAt;
}
