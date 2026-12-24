package com.devown.review.dto;

import com.devown.user.dto.PersonDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public record ReviewRequest(@NotBlank String recipientId, @Min(1) @Max(5) int score, @Size(max = 1000) String comment) {
    }

    public record ReviewDto(String id, PersonDto author, PersonDto recipient, int score, String comment, Instant createdAt) {
    }

    /** Colaboración registrada en Devown, a diferencia de la experiencia que cada persona escribe en su perfil. */
    public record HistoryItemDto(String projectName, String title, Instant finishedAt, Double score) {
    }

    public record CollaboratorDto(PersonDto person, long projects, String lastProject) {
    }

    public record ProfileStatsDto(long followers, long following, long completedProjects, Double rating, long reviews) {
    }

    /** Estadísticas privadas del plan Pro. */
    public record MyStatsDto(ProfileStatsDto profile, long activeProjects, long openOpportunities,
                             long applicationsSent, long applicationsAccepted, long agreedCents) {
    }
}
