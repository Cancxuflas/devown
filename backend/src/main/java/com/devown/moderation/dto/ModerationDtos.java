package com.devown.moderation.dto;

import com.devown.moderation.model.ReportStatus;
import com.devown.moderation.model.ReportTarget;
import com.devown.user.dto.PersonDto;
import com.devown.user.model.PlatformRole;
import com.devown.user.model.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ModerationDtos {

    private ModerationDtos() {
    }

    public record ReportRequest(@NotNull ReportTarget targetType, @NotBlank String targetId,
                                @NotBlank @Size(max = 1000) String reason) {
    }

    public record ResolveReportRequest(boolean removeContent, boolean suspendUser, @Size(max = 1000) String note) {
    }

    public record UserStatusRequest(@NotNull UserStatus status) {
    }

    public record ReportDto(String id, PersonDto reporter, ReportTarget targetType, PersonDto targetOwner, String excerpt,
                            String reason, ReportStatus status, String resolution, Instant createdAt) {
    }

    public record AdminUserDto(String id, String email, String displayName, PlatformRole role, UserStatus status,
                               Instant createdAt) {
    }
}
