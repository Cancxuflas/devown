package com.devown.organization.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("organizations")
@Getter
@Setter
@NoArgsConstructor
public class Organization {

    @Id
    private String id;
    private String ownerId;
    private String name;
    private String description;
    private OrgPlan plan = OrgPlan.FREE;
    private OrgStatus status = OrgStatus.ACTIVE;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
