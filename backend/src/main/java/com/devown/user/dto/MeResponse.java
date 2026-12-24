package com.devown.user.dto;

import com.devown.user.model.UserPlan;
import com.devown.user.model.PlatformRole;
import com.devown.user.model.ConnectionType;
import com.devown.user.model.PortfolioLink;
import com.devown.user.model.Visibility;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Datos completos del propio usuario. */
public record MeResponse(
        String id,
        String email,
        String displayName,
        String headline,
        String bio,
        String location,
        String avatarId,
        List<String> skills,
        List<PortfolioLink> portfolio,
        Map<ConnectionType, String> connections,
        boolean hasCv,
        Visibility profileVisibility,
        Visibility cvVisibility,
        PlatformRole role,
        UserPlan plan,
        boolean hasPassword,
        Instant createdAt) {
}
