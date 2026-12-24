package com.devown.organization.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.HashSet;
import java.util.Set;

/**
 * Rol dentro de una organización. Cada organización tiene OWNER, ADMIN y MEMBER (system = true);
 * los roles personalizados (plan Business) se añadirán después.
 */
@Document("roles")
@CompoundIndex(name = "org_name_unique", def = "{'organizationId': 1, 'name': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Role {

    @Id
    private String id;
    private String organizationId;
    private String name;
    private Set<Permission> permissions = new HashSet<>();
    private boolean system;
}
