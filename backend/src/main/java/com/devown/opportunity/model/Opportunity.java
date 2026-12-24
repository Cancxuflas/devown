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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Document("opportunities")
@CompoundIndex(name = "status_date", def = "{'status': 1, 'visibility': 1, 'createdAt': -1}")
@CompoundIndex(name = "status_skills", def = "{'status': 1, 'skills': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Opportunity {

    @Id
    private String id;

    @Indexed
    private String publisherId;

    @Indexed(sparse = true)
    private String organizationId;

    private String title;
    private String description;
    private String sector;
    private List<String> skills = new ArrayList<>();

    /** Presupuesto total en céntimos, para evitar errores de redondeo. */
    private Long budgetCents;
    private int slots;
    private int freeSlots;
    private boolean remote;
    private String location;
    private LocalDate dueDate;
    private OpportunityVisibility visibility = OpportunityVisibility.PUBLIC;
    private OpportunityStatus status = OpportunityStatus.OPEN;

    /** Proyecto creado al aceptar al primer colaborador. */
    private String projectId;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
