package com.devown.opportunity.dto;

import com.devown.opportunity.model.OpportunityVisibility;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record OpportunityRequest(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 60) String sector,
        @NotNull @Size(max = 15) List<@NotBlank @Size(max = 40) String> skills,
        @PositiveOrZero @Max(100_000_000_00L) Long budgetCents,
        @Min(1) @Max(50) int slots,
        boolean remote,
        @Size(max = 120) String location,
        @FutureOrPresent LocalDate dueDate,
        OpportunityVisibility visibility,
        String organizationId) {
}
