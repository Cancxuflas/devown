package com.devown.opportunity.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("applications")
@CompoundIndex(name = "opportunity_date", def = "{'opportunityId': 1, 'createdAt': -1}")
@CompoundIndex(name = "user_date", def = "{'userId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Application {

    @Id
    private String id;
    private String opportunityId;

    /** Profesional que participaría, tanto en solicitudes como en invitaciones. */
    private String userId;
    private String createdBy;
    private ApplicationKind kind;
    private ApplicationState state = ApplicationState.PENDING;
    private String message;
    private String portfolioUrl;
    private String roleTitle;
    private Long amountCents;
    private String terms;
    private Integer agreementVersion;

    /**
     * "oportunidad:usuario" mientras está pendiente o aceptada. El índice único impide duplicados y,
     * al quedar vacío, permite volver a solicitar sin perder el historial.
     */
    @Indexed(unique = true, sparse = true)
    private String activeKey;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
