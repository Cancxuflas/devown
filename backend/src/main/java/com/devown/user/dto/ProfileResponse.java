package com.devown.user.dto;

import com.devown.user.model.PortfolioLink;

import java.time.Instant;
import java.util.List;

/** Perfil visible para otros usuarios. No incluye email ni datos privados. */
public record ProfileResponse(
        String id,
        String displayName,
        String headline,
        String bio,
        String location,
        String avatarId,
        List<String> skills,
        List<PortfolioLink> portfolio,
        boolean cvAvailable,
        Instant memberSince) {
}
