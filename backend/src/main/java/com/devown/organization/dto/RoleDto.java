package com.devown.organization.dto;

import com.devown.organization.model.Permission;

import java.util.Set;

public record RoleDto(String id, String name, Set<Permission> permissions, boolean system) {
}
