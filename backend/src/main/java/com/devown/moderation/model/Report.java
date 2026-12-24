package com.devown.moderation.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("reports")
@CompoundIndex(name = "status_date", def = "{'status': 1, 'createdAt': 1}")
@CompoundIndex(name = "reporter_target", def = "{'reporterId': 1, 'targetId': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Report {

    @Id
    private String id;
    private String reporterId;
    private ReportTarget targetType;
    private String targetId;

    /** Autor del contenido denunciado. */
    private String targetOwnerId;

    /** Copia del contenido en el momento de la denuncia. */
    private String excerpt;
    private String reason;
    private ReportStatus status = ReportStatus.OPEN;
    private String resolution;
    private String resolvedBy;

    @CreatedDate
    private Instant createdAt;
}
