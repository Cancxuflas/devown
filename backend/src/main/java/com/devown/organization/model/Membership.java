package com.devown.organization.model;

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

/**
 * Relación usuario-organización. Un usuario puede tener una membresía en varias organizaciones,
 * con un rol distinto en cada una.
 */
@Document("memberships")
@CompoundIndex(name = "org_user_unique", def = "{'organizationId': 1, 'userId': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Membership {

    @Id
    private String id;

    private String organizationId;

    @Indexed
    private String userId;

    private String roleId;
    private MembershipStatus status;
    private String invitedBy;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
