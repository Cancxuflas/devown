package com.devown.audit.dto;

import com.devown.user.dto.PersonDto;

import java.time.Instant;

public record AuditLogDto(String id, PersonDto actor, String action, String targetId, String detail, Instant createdAt) {
}
