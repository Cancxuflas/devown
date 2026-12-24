package com.devown.organization.dto;

import com.devown.organization.model.MembershipStatus;

import java.time.Instant;

public record MemberDto(
        String userId,
        String displayName,
        String headline,
        String avatarId,
        String roleId,
        String roleName,
        MembershipStatus status,
        Instant since) {
}
