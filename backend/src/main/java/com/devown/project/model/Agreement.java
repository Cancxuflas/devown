package com.devown.project.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Remuneración y condiciones de un colaborador. Cada cambio crea una versión nueva que debe aceptar la
 * otra parte; mientras tanto sigue vigente la anterior. Devown solo lo registra: no mueve dinero.
 */
@Document("agreements")
@CompoundIndex(name = "agreement_version", def = "{'projectId': 1, 'userId': 1, 'version': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Agreement {

    @Id
    private String id;
    private String projectId;
    private String userId;
    private int version;
    private long amountCents;
    private String terms;
    private AgreementStatus status = AgreementStatus.PROPOSED;
    private String proposedBy;
    private String respondedBy;
    private Instant respondedAt;

    @CreatedDate
    private Instant createdAt;
}
