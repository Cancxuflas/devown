package com.devown.organization;

import com.devown.audit.AuditService;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.organization.dto.RoleRequest;
import com.devown.organization.model.OrgPlan;
import com.devown.plan.PlanService;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.organization.OrganizationAccess.Access;
import com.devown.organization.dto.ChangeRoleRequest;
import com.devown.organization.dto.CreateOrganizationRequest;
import com.devown.organization.dto.InvitationDto;
import com.devown.organization.dto.InviteMemberRequest;
import com.devown.organization.dto.MemberDto;
import com.devown.organization.dto.OrganizationDto;
import com.devown.organization.dto.RoleDto;
import com.devown.organization.dto.UpdateOrganizationRequest;
import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import com.devown.organization.model.OrgStatus;
import com.devown.organization.model.Organization;
import com.devown.organization.model.Permission;
import com.devown.organization.model.Role;
import com.devown.organization.model.SystemRoles;
import com.devown.user.UserRepository;
import com.devown.user.model.User;
import com.devown.user.model.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final RoleRepository roles;
    private final UserRepository users;
    private final OrganizationAccess access;
    private final PlanService plans;
    private final AuditService audit;
    private final NotificationService notifications;

    // ---------------------------------------------------------------- organizaciones

    public OrganizationDto create(String userId, CreateOrganizationRequest req) {
        Organization org = new Organization();
        org.setName(req.name().trim());
        org.setDescription(req.description() == null ? null : req.description().trim());
        org.setOwnerId(userId);
        org = organizations.save(org);

        // MongoDB local no ofrece transacciones sin réplica: si algo falla, se deshace a mano.
        try {
            Role owner = saveRole(org.getId(), SystemRoles.OWNER, EnumSet.allOf(Permission.class));
            saveRole(org.getId(), SystemRoles.ADMIN, EnumSet.allOf(Permission.class));
            saveRole(org.getId(), SystemRoles.MEMBER, EnumSet.noneOf(Permission.class));

            Membership membership = new Membership();
            membership.setOrganizationId(org.getId());
            membership.setUserId(userId);
            membership.setRoleId(owner.getId());
            membership.setStatus(MembershipStatus.ACTIVE);
            memberships.save(membership);

            return toDto(org, owner);
        } catch (RuntimeException e) {
            memberships.deleteByOrganizationId(org.getId());
            roles.deleteByOrganizationId(org.getId());
            organizations.deleteById(org.getId());
            throw e;
        }
    }

    public List<OrganizationDto> listMine(String userId) {
        List<Membership> mine = memberships.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE);
        if (mine.isEmpty()) {
            return List.of();
        }
        Map<String, Organization> orgById = organizations
                .findAllById(mine.stream().map(Membership::getOrganizationId).toList()).stream()
                .collect(Collectors.toMap(Organization::getId, Function.identity()));
        Map<String, Role> roleById = roles
                .findAllById(mine.stream().map(Membership::getRoleId).toList()).stream()
                .collect(Collectors.toMap(Role::getId, Function.identity()));

        return mine.stream()
                .filter(m -> orgById.containsKey(m.getOrganizationId()) && roleById.containsKey(m.getRoleId()))
                .map(m -> toDto(orgById.get(m.getOrganizationId()), roleById.get(m.getRoleId())))
                .filter(dto -> dto.status() == OrgStatus.ACTIVE)
                .toList();
    }

    public OrganizationDto get(String orgId, String userId) {
        Access a = access.requireMember(orgId, userId);
        return toDto(getOrThrow(orgId), a.role());
    }

    public OrganizationDto update(String orgId, String userId, UpdateOrganizationRequest req) {
        Access a = access.require(orgId, userId, Permission.ORG_UPDATE);
        Organization org = getOrThrow(orgId);
        if (req.name() != null) org.setName(req.name().trim());
        if (req.description() != null) org.setDescription(req.description().trim());
        return toDto(organizations.save(org), a.role());
    }

    public List<RoleDto> listRoles(String orgId, String userId) {
        access.requireMember(orgId, userId);
        return roles.findByOrganizationId(orgId).stream()
                .map(OrganizationService::toRoleDto)
                .toList();
    }

    public OrganizationDto changePlan(String orgId, String userId, OrgPlan plan) {
        Access a = access.requireMember(orgId, userId);
        if (!SystemRoles.isOwner(a.role())) {
            throw ApiException.forbidden("OWNER_ONLY", "Solo el propietario puede cambiar el plan");
        }
        Organization org = getOrThrow(orgId);
        org.setPlan(plan);
        audit.log(userId, "ORGANIZATION_PLAN_CHANGED", orgId, "Plan " + plan);
        return toDto(organizations.save(org), a.role());
    }

    // ---------------------------------------------------------------- roles personalizados

    public RoleDto createRole(String orgId, String userId, RoleRequest req) {
        Access a = access.require(orgId, userId, Permission.MEMBERS_MANAGE_ROLES);
        plans.requireBusiness(orgId);
        requireNoEscalation(a, req.permissions());
        Role role = new Role();
        role.setOrganizationId(orgId);
        role.setName(req.name().trim());
        role.setPermissions(new HashSet<>(req.permissions()));
        role = roles.save(role); // el índice único impide nombres repetidos
        audit.log(userId, "ROLE_CREATED", orgId, "Rol creado: " + role.getName());
        return toRoleDto(role);
    }

    public RoleDto updateRole(String orgId, String userId, String roleId, RoleRequest req) {
        Role role = requireEditableRole(orgId, userId, roleId, req.permissions());
        plans.requireBusiness(orgId);
        role.setName(req.name().trim());
        role.setPermissions(new HashSet<>(req.permissions()));
        role = roles.save(role);
        audit.log(userId, "ROLE_UPDATED", orgId, "Rol actualizado: " + role.getName());
        return toRoleDto(role);
    }

    public void deleteRole(String orgId, String userId, String roleId) {
        Role role = requireEditableRole(orgId, userId, roleId, Set.of());
        if (memberships.existsByRoleIdAndStatusIn(roleId, EnumSet.of(MembershipStatus.ACTIVE, MembershipStatus.INVITED))) {
            throw ApiException.conflict("ROLE_IN_USE", "Hay miembros con este rol");
        }
        roles.delete(role);
        audit.log(userId, "ROLE_DELETED", orgId, "Rol eliminado: " + role.getName());
    }

    private Role requireEditableRole(String orgId, String userId, String roleId, Set<Permission> wanted) {
        Access a = access.require(orgId, userId, Permission.MEMBERS_MANAGE_ROLES);
        Role role = roleOrThrow(orgId, roleId);
        if (role.isSystem()) {
            throw ApiException.forbidden("SYSTEM_ROLE", "Los roles predefinidos no se pueden modificar");
        }
        if (role.getId().equals(a.role().getId())) {
            throw ApiException.forbidden("SELF_ROLE_CHANGE", "No puedes modificar tu propio rol");
        }
        requireNoEscalation(a, role.getPermissions());
        requireNoEscalation(a, wanted);
        return role;
    }

    /** Nadie puede dar, quitar ni gestionar permisos que no tiene. */
    private static void requireNoEscalation(Access actor, Set<Permission> permissions) {
        if (!actor.role().getPermissions().containsAll(permissions)) {
            throw ApiException.forbidden("PERMISSION_ESCALATION", "No puedes gestionar permisos que tú no tienes");
        }
    }

    private void requireOverMember(Access actor, String orgId, Membership target) {
        requireNoEscalation(actor, roleOrThrow(orgId, target.getRoleId()).getPermissions());
    }

    // ---------------------------------------------------------------- miembros

    public PageResponse<MemberDto> listMembers(String orgId, String userId, PageParams params) {
        Access a = access.requireMember(orgId, userId);
        Set<MembershipStatus> visible = a.has(Permission.MEMBERS_INVITE)
                ? EnumSet.of(MembershipStatus.ACTIVE, MembershipStatus.INVITED)
                : EnumSet.of(MembershipStatus.ACTIVE);

        Page<Membership> page = memberships.findByOrganizationIdAndStatusIn(
                orgId, visible, PageRequest.of(params.page(), params.size(), Sort.by("createdAt")));
        return PageResponse.of(toMemberDtos(orgId, page.getContent()), params, page.getTotalElements());
    }

    public MemberDto invite(String orgId, String actorId, InviteMemberRequest req) {
        Access a = access.require(orgId, actorId, Permission.MEMBERS_INVITE);
        Role role = roleOrThrow(orgId, req.roleId());
        if (SystemRoles.isOwner(role)) {
            throw ApiException.forbidden("OWNER_ROLE_NOT_ASSIGNABLE", "No se puede asignar el rol de propietario");
        }

        requireNoEscalation(a, role.getPermissions());

        User target = users.findByEmail(req.email().trim().toLowerCase(Locale.ROOT))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "No hay ningún usuario con ese email"));

        Membership membership = memberships.findByOrganizationIdAndUserId(orgId, target.getId()).orElse(null);
        if (membership != null && membership.getStatus() == MembershipStatus.ACTIVE) {
            throw ApiException.conflict("ALREADY_MEMBER", "Esa persona ya es miembro de la organización");
        }
        if (membership != null && membership.getStatus() == MembershipStatus.INVITED) {
            throw ApiException.conflict("ALREADY_INVITED", "Esa persona ya tiene una invitación pendiente");
        }
        plans.requireRoomForMember(orgId);
        if (membership == null) {
            membership = new Membership();
            membership.setOrganizationId(orgId);
            membership.setUserId(target.getId());
        }
        membership.setRoleId(role.getId());
        membership.setStatus(MembershipStatus.INVITED);
        membership.setInvitedBy(actorId);
        membership = memberships.save(membership);
        audit.log(actorId, "MEMBER_INVITED", orgId, "Invitación enviada");
        notifications.send(target.getId(), NotificationType.ORGANIZATION,
                "Te han invitado a " + getOrThrow(orgId).getName(), "/organizaciones");

        return toMemberDtos(orgId, List.of(membership)).get(0);
    }

    public MemberDto changeRole(String orgId, String actorId, String targetUserId, ChangeRoleRequest req) {
        Access a = access.require(orgId, actorId, Permission.MEMBERS_MANAGE_ROLES);
        if (actorId.equals(targetUserId)) {
            throw ApiException.forbidden("SELF_ROLE_CHANGE", "No puedes cambiar tu propio rol");
        }
        Organization org = getOrThrow(orgId);
        if (org.getOwnerId().equals(targetUserId)) {
            throw ApiException.forbidden("OWNER_PROTECTED", "No se puede modificar al propietario");
        }
        Role role = roleOrThrow(orgId, req.roleId());
        if (SystemRoles.isOwner(role)) {
            throw ApiException.forbidden("OWNER_ROLE_NOT_ASSIGNABLE", "No se puede asignar el rol de propietario");
        }
        Membership membership = memberships.findByOrganizationIdAndUserId(orgId, targetUserId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Miembro no encontrado"));
        requireOverMember(a, orgId, membership);
        requireNoEscalation(a, role.getPermissions());
        membership.setRoleId(role.getId());
        membership = memberships.save(membership);
        audit.log(actorId, "MEMBER_ROLE_CHANGED", orgId, "Rol cambiado a " + role.getName());
        return toMemberDtos(orgId, List.of(membership)).get(0);
    }

    /** Expulsar a un miembro, o abandonar la organización si el objetivo es uno mismo. */
    public void removeMember(String orgId, String actorId, String targetUserId) {
        Access a = access.requireMember(orgId, actorId);
        Organization org = getOrThrow(orgId);
        if (org.getOwnerId().equals(targetUserId)) {
            throw ApiException.forbidden("OWNER_PROTECTED", "El propietario no puede salir ni ser expulsado");
        }
        if (!actorId.equals(targetUserId)) { // abandonar no requiere permisos especiales
            access.require(orgId, actorId, Permission.MEMBERS_REMOVE);
        }
        Membership membership = memberships.findByOrganizationIdAndUserId(orgId, targetUserId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Miembro no encontrado"));
        if (!actorId.equals(targetUserId)) {
            requireOverMember(a, orgId, membership);
        }
        membership.setStatus(MembershipStatus.REMOVED);
        memberships.save(membership);
        audit.log(actorId, "MEMBER_REMOVED", orgId, "Un miembro deja la organización");
    }

    // ---------------------------------------------------------------- invitaciones (del usuario actual)

    public List<InvitationDto> myInvitations(String userId) {
        List<Membership> invited = memberships.findByUserIdAndStatus(userId, MembershipStatus.INVITED);
        if (invited.isEmpty()) {
            return List.of();
        }
        Map<String, Organization> orgById = organizations
                .findAllById(invited.stream().map(Membership::getOrganizationId).toList()).stream()
                .collect(Collectors.toMap(Organization::getId, Function.identity()));
        Map<String, Role> roleById = roles
                .findAllById(invited.stream().map(Membership::getRoleId).toList()).stream()
                .collect(Collectors.toMap(Role::getId, Function.identity()));

        return invited.stream()
                .filter(m -> orgById.containsKey(m.getOrganizationId()))
                .map(m -> new InvitationDto(
                        m.getOrganizationId(),
                        orgById.get(m.getOrganizationId()).getName(),
                        roleById.containsKey(m.getRoleId()) ? roleById.get(m.getRoleId()).getName() : null,
                        m.getUpdatedAt() != null ? m.getUpdatedAt() : m.getCreatedAt()))
                .toList();
    }

    public void acceptInvitation(String orgId, String userId) {
        Membership m = pendingInvitation(orgId, userId);
        m.setStatus(MembershipStatus.ACTIVE);
        memberships.save(m);
    }

    public void declineInvitation(String orgId, String userId) {
        Membership m = pendingInvitation(orgId, userId);
        m.setStatus(MembershipStatus.DECLINED);
        memberships.save(m);
    }

    // ---------------------------------------------------------------- utilidades

    private Membership pendingInvitation(String orgId, String userId) {
        return memberships.findByOrganizationIdAndUserId(orgId, userId)
                .filter(m -> m.getStatus() == MembershipStatus.INVITED)
                .orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitación no encontrada"));
    }

    private Organization getOrThrow(String orgId) {
        return organizations.findById(orgId)
                .filter(o -> o.getStatus() == OrgStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("ORGANIZATION_NOT_FOUND", "Organización no encontrada"));
    }

    private Role roleOrThrow(String orgId, String roleId) {
        return roles.findByIdAndOrganizationId(roleId, orgId)
                .orElseThrow(() -> ApiException.badRequest("ROLE_NOT_FOUND", "El rol no existe en esta organización"));
    }

    private static RoleDto toRoleDto(Role r) {
        return new RoleDto(r.getId(), r.getName(), r.getPermissions(), r.isSystem());
    }

    private Role saveRole(String orgId, String name, Collection<Permission> permissions) {
        Role role = new Role();
        role.setOrganizationId(orgId);
        role.setName(name);
        role.setPermissions(new HashSet<>(permissions));
        role.setSystem(true);
        return roles.save(role);
    }

    private OrganizationDto toDto(Organization org, Role myRole) {
        return new OrganizationDto(org.getId(), org.getName(), org.getDescription(), org.getPlan(), org.getStatus(),
                org.getOwnerId(), myRole.getId(), myRole.getName(), myRole.getPermissions(), org.getCreatedAt());
    }

    private List<MemberDto> toMemberDtos(String orgId, List<Membership> list) {
        Map<String, User> userById = users
                .findAllById(list.stream().map(Membership::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<String, Role> roleById = roles.findByOrganizationId(orgId).stream()
                .collect(Collectors.toMap(Role::getId, Function.identity()));

        return list.stream().map(m -> {
            User u = userById.get(m.getUserId());
            Role r = roleById.get(m.getRoleId());
            return new MemberDto(
                    m.getUserId(),
                    u != null ? u.getDisplayName() : null,
                    u != null ? u.getHeadline() : null,
                    u != null ? u.getAvatarFileId() : null,
                    m.getRoleId(),
                    r != null ? r.getName() : null,
                    m.getStatus(),
                    m.getCreatedAt());
        }).toList();
    }
}
