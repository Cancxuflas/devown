package com.devown.organization.dto;

import com.devown.organization.model.OrgPlan;
import com.devown.organization.model.OrgStatus;
import com.devown.organization.model.Permission;

import java.time.Instant;
import java.util.Set;

/** Organización vista por uno de sus miembros, con su rol y permisos. */
public record OrganizationDto(
        String id,
        String name,
        String description,
        OrgPlan plan,
        OrgStatus status,
        String ownerId,
        String myRoleId,
        String myRoleName,
        Set<Permission> myPermissions,
        Instant createdAt) {
}
