package com.devown.organization.dto;

import com.devown.organization.model.Permission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record RoleRequest(@NotBlank @Size(max = 40) String name, @NotNull Set<Permission> permissions) {
}
