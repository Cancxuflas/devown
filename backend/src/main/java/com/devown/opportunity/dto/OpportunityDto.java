package com.devown.opportunity.dto;

import com.devown.opportunity.model.ApplicationState;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.opportunity.model.OpportunityVisibility;
import com.devown.user.dto.PersonDto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record OpportunityDto(
        String id, String title, String description, String sector, List<String> skills, Long budgetCents,
        int slots, int freeSlots, boolean remote, String location, LocalDate dueDate,
        OpportunityVisibility visibility, OpportunityStatus status,
        PersonDto publisher, String organizationId, String organizationName,
        boolean canManage, ApplicationState myApplication, String projectId, Instant createdAt) {
}
