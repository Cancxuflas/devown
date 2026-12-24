package com.devown.project;

import com.devown.common.exception.ApiException;
import com.devown.organization.OrganizationAccess;
import com.devown.organization.model.Permission;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectMember;
import com.devown.project.model.ProjectPermission;
import com.devown.project.model.ProjectRole;
import com.devown.project.model.ProjectStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Set;

/**
 * Autorización dentro de un proyecto. Acceden los miembros del equipo y quienes tienen PROJECTS_MANAGE
 * en la organización propietaria; para el resto el proyecto no existe (404).
 */
@Service
@RequiredArgsConstructor
public class ProjectAccess {

    private final ProjectRepository projects;
    private final OrganizationAccess organizationAccess;

    /** member es null si el acceso viene solo de la organización. */
    public record Grant(Project project, ProjectMember member, boolean manager) {

        public boolean has(ProjectPermission permission) {
            return manager || (active() && member.getPermissions().contains(permission));
        }

        public boolean active() {
            return manager || (member != null && member.getStatus() == MemberStatus.ACTIVE);
        }

        public Set<ProjectPermission> permissions() {
            if (manager) {
                return EnumSet.allOf(ProjectPermission.class);
            }
            return active() ? member.getPermissions() : Set.of();
        }
    }

    /** Miembro, aunque todavía tenga las condiciones pendientes. */
    public Grant requireAccess(String projectId, String userId) {
        Project p = projects.findById(projectId).orElseThrow(ProjectAccess::notFound);
        ProjectMember member = p.member(userId).orElse(null);
        boolean manager = (member != null && member.getRole() == ProjectRole.LEAD)
                || (p.getOrganizationId() != null
                && organizationAccess.can(p.getOrganizationId(), userId, Permission.PROJECTS_MANAGE));
        if (member == null && !manager) {
            throw notFound();
        }
        return new Grant(p, member, manager);
    }

    public Grant requireActive(String projectId, String userId) {
        Grant grant = requireAccess(projectId, userId);
        if (!grant.active()) {
            throw ApiException.forbidden("AGREEMENT_PENDING", "Acepta primero las condiciones del proyecto");
        }
        return grant;
    }

    public Grant require(String projectId, String userId, ProjectPermission permission) {
        Grant grant = requireActive(projectId, userId);
        if (!grant.has(permission)) {
            throw ApiException.forbidden("MISSING_PERMISSION", "No tienes permiso para realizar esta acción");
        }
        return grant;
    }

    public static void requireOpen(Project project) {
        if (project.getStatus() != ProjectStatus.ACTIVE) {
            throw ApiException.conflict("PROJECT_FINISHED", "El proyecto está finalizado");
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("PROJECT_NOT_FOUND", "Proyecto no encontrado");
    }
}
