package com.devown.opportunity.dto;

import com.devown.opportunity.model.ApplicationKind;
import com.devown.opportunity.model.ApplicationState;
import com.devown.user.dto.PersonDto;

import java.time.Instant;

public record ApplicationDto(
        String id, String opportunityId, String opportunityTitle, PersonDto person, ApplicationKind kind,
        ApplicationState state, String message, String portfolioUrl, String roleTitle, Long amountCents, String terms,
        boolean canRespond, boolean canCancel, String projectId, Instant createdAt) {
}
