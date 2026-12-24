package com.devown.organization.dto;

import java.time.Instant;

public record InvitationDto(
        String organizationId,
        String organizationName,
        String roleName,
        Instant invitedAt) {
}
