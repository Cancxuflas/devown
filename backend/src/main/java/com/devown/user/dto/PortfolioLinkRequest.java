package com.devown.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PortfolioLinkRequest(
        @NotBlank @Size(max = 80) String title,
        @NotBlank @Size(max = 300)
        @Pattern(regexp = "^https?://.+", message = "La URL debe empezar por http:// o https://") String url) {
}
