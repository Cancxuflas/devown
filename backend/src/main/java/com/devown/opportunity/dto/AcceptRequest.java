package com.devown.opportunity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Condiciones que se proponen al aceptar una solicitud; el colaborador deberá aceptarlas después. */
public record AcceptRequest(
        @Size(max = 80) String roleTitle,
        @PositiveOrZero @Max(100_000_000_00L) Long amountCents,
        @Size(max = 2000) String terms) {
}
