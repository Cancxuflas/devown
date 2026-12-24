package com.devown.opportunity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ApplyRequest(
        @NotBlank @Size(max = 2000) String message,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://.+", message = "La URL debe empezar por http:// o https://") String portfolioUrl,
        @Size(max = 80) String roleTitle,
        @PositiveOrZero @Max(100_000_000_00L) Long amountCents) {
}
