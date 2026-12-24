package com.devown.opportunity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** La invitación ya incluye las condiciones: aceptarla equivale a aceptar el acuerdo. */
public record InviteRequest(
        @NotBlank String userId,
        @NotBlank @Size(max = 2000) String message,
        @NotBlank @Size(max = 80) String roleTitle,
        @NotNull @PositiveOrZero @Max(100_000_000_00L) Long amountCents,
        @Size(max = 2000) String terms) {
}
