package com.devown.user.dto;

import java.time.Instant;

/** Repositorio público de GitHub. */
public record RepositoryDto(String name, String description, String url, String language, int stars, Instant updatedAt) {
}
