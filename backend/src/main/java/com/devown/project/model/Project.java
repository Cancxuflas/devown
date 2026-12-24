package com.devown.project.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Document("projects")
@CompoundIndex(name = "member_status", def = "{'members.userId': 1, 'status': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Project {

    @Id
    private String id;

    /** Bloqueo optimista: el equipo se guarda dentro del documento. */
    @Version
    private Long version;

    @Indexed(unique = true, sparse = true)
    private String opportunityId;

    @Indexed
    private String ownerId;

    /** Organización a la que pertenece, si no es un proyecto personal. */
    @Indexed(sparse = true)
    private String organizationId;

    private String name;
    private String description;
    private LocalDate dueDate;
    private ProjectStatus status = ProjectStatus.ACTIVE;
    private List<ProjectMember> members = new ArrayList<>();
    private Instant finishedAt;

    @CreatedDate
    private Instant createdAt;

    public Optional<ProjectMember> member(String userId) {
        return members.stream()
                .filter(m -> m.getUserId().equals(userId) && m.getStatus() != MemberStatus.REMOVED)
                .findFirst();
    }

    public List<String> activeMemberIds() {
        return members.stream().filter(m -> m.getStatus() == MemberStatus.ACTIVE).map(ProjectMember::getUserId).toList();
    }
}
