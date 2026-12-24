package com.devown.project.dto;

import com.devown.project.model.AgreementStatus;
import com.devown.project.model.DeliverableState;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.ProjectPermission;
import com.devown.project.model.ProjectRole;
import com.devown.project.model.ProjectStatus;
import com.devown.project.model.TaskState;
import com.devown.user.dto.PersonDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Peticiones y respuestas del espacio de proyecto. */
public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateProjectRequest(@NotBlank @Size(max = 120) String name, @Size(max = 4000) String description,
                                       LocalDate dueDate, String organizationId) {
    }

    /** Actualización parcial: los campos a null no se modifican. */
    public record UpdateProjectRequest(
            @Size(max = 120) @Pattern(regexp = ".*\\S.*", message = "El nombre no puede estar vacío") String name,
            @Size(max = 4000) String description, LocalDate dueDate) {
    }

    public record AddMemberRequest(@NotBlank String userId, @NotBlank @Size(max = 80) String title,
                                   @NotNull @PositiveOrZero @Max(100_000_000_00L) Long amountCents,
                                   @Size(max = 2000) String terms) {
    }

    public record UpdateMemberRequest(@Size(max = 80) String title, Set<ProjectPermission> permissions) {
    }

    public record MemberInfoDto(PersonDto person, ProjectRole role, String title, Set<ProjectPermission> permissions,
                                MemberStatus status, Instant joinedAt) {
    }

    public record ProjectSummaryDto(String id, String name, ProjectStatus status, LocalDate dueDate, int memberCount,
                                    int totalTasks, int doneTasks, MemberStatus myStatus, Instant createdAt) {
    }

    /** Si el usuario aún no ha aceptado las condiciones, el equipo llega vacío. */
    public record ProjectDto(String id, String name, String description, ProjectStatus status, LocalDate dueDate,
                             String opportunityId, String organizationId, String ownerId, List<MemberInfoDto> members,
                             MemberStatus myStatus, ProjectRole myRole, Set<ProjectPermission> myPermissions,
                             int totalTasks, int doneTasks, Instant createdAt, Instant finishedAt) {
    }

    public record TaskRequest(@NotBlank @Size(max = 160) String title, @Size(max = 2000) String description,
                              String assigneeId, LocalDate dueDate) {
    }

    public record TaskStateRequest(@NotNull TaskState state) {
    }

    public record TaskDto(String id, String title, String description, PersonDto assignee, TaskState state,
                          LocalDate dueDate, boolean canMove) {
    }

    public record ReviewDeliverableRequest(boolean approved, @Size(max = 1000) String comment) {
    }

    public record DeliverableDto(String id, String title, String note, String taskId, PersonDto author,
                                 DeliverableState state, String reviewComment, String fileName, Long fileSize,
                                 Instant createdAt) {
    }

    public record AgreementRequest(@NotBlank String userId, @NotNull @PositiveOrZero @Max(100_000_000_00L) Long amountCents,
                                   @Size(max = 2000) String terms) {
    }

    public record AgreementDto(String id, PersonDto person, int version, long amountCents, String terms,
                               AgreementStatus status, PersonDto proposedBy, boolean canRespond, Instant createdAt,
                               Instant respondedAt) {
    }
}
