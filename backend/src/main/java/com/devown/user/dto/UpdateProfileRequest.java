package com.devown.user.dto;

import com.devown.user.model.Visibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Actualización parcial: los campos a null no se modifican.
 */
public record UpdateProfileRequest(
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "El nombre no puede estar vacío") String displayName,
        @Size(max = 120) String headline,
        @Size(max = 2000) String bio,
        @Size(max = 120) String location,
        @Size(max = 30) List<@NotBlank @Size(max = 40) String> skills,
        @Size(max = 10) List<@Valid PortfolioLinkRequest> portfolio,
        Visibility profileVisibility,
        Visibility cvVisibility) {
}
