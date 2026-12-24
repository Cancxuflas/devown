package com.devown.organization.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Actualización parcial: los campos a null no se modifican. */
public record UpdateOrganizationRequest(
        @Size(min = 2, max = 80) @Pattern(regexp = ".*\\S.*", message = "El nombre no puede estar vacío") String name,
        @Size(max = 500) String description) {
}
