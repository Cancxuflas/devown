package com.devown.project.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
public class ProjectMember {

    private String userId;
    private ProjectRole role = ProjectRole.COLLABORATOR;
    private String title;
    private Set<ProjectPermission> permissions = new HashSet<>();
    private MemberStatus status = MemberStatus.PENDING;
    private Instant joinedAt;
}
