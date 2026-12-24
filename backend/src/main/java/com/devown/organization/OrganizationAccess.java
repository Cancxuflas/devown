package com.devown.organization;

import java.util.List;
import com.devown.common.exception.ApiException;
import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import com.devown.organization.model.Permission;
import com.devown.organization.model.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Comprobaciones de pertenencia y permisos en una organización. Se ejecutan siempre en el servidor.
 * Si el usuario no es miembro se responde 404 (y no 403) para no revelar que la organización existe.
 */
@Service
@RequiredArgsConstructor
public class OrganizationAccess {

    private final MembershipRepository memberships;
    private final RoleRepository roles;

    public record Access(Membership membership, Role role) {
        public boolean has(Permission permission) {
            return role.getPermissions().contains(permission);
        }
    }

    public Access requireMember(String organizationId, String userId) {
        Membership membership = memberships.findByOrganizationIdAndUserId(organizationId, userId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("ORGANIZATION_NOT_FOUND", "Organización no encontrada"));
        Role role = roles.findById(membership.getRoleId())
                .orElseThrow(() -> new IllegalStateException("Rol inexistente en la membresía " + membership.getId()));
        return new Access(membership, role);
    }

    /** Igual que require, pero sin lanzar excepción. */
    public boolean can(String organizationId, String userId, Permission permission) {
        return memberships.findByOrganizationIdAndUserId(organizationId, userId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .flatMap(m -> roles.findById(m.getRoleId()))
                .map(r -> r.getPermissions().contains(permission))
                .orElse(false);
    }

    public List<String> organizationsWith(String userId, Permission permission) {
        return memberships.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE).stream()
                .map(Membership::getOrganizationId)
                .filter(id -> can(id, userId, permission))
                .toList();
    }

    public Access require(String organizationId, String userId, Permission permission) {
        Access access = requireMember(organizationId, userId);
        if (!access.has(permission)) {
            throw ApiException.forbidden("MISSING_PERMISSION", "No tienes permiso para realizar esta acción");
        }
        return access;
    }
}
