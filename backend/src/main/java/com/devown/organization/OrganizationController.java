package com.devown.organization;

import com.devown.organization.dto.RoleRequest;
import org.springframework.web.bind.annotation.PutMapping;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.organization.dto.ChangeRoleRequest;
import com.devown.organization.dto.CreateOrganizationRequest;
import com.devown.organization.dto.InvitationDto;
import com.devown.organization.dto.InviteMemberRequest;
import com.devown.organization.dto.MemberDto;
import com.devown.organization.dto.OrganizationDto;
import com.devown.organization.dto.RoleDto;
import com.devown.organization.dto.UpdateOrganizationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
@Tag(name = "Organizaciones")
public class OrganizationController {

    private final OrganizationService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una organización (el creador pasa a ser propietario)")
    public OrganizationDto create(@Valid @RequestBody CreateOrganizationRequest request) {
        return service.create(CurrentUser.id(), request);
    }

    @GetMapping
    @Operation(summary = "Organizaciones a las que pertenezco")
    public List<OrganizationDto> mine() {
        return service.listMine(CurrentUser.id());
    }

    @GetMapping("/invitations")
    @Operation(summary = "Mis invitaciones pendientes")
    public List<InvitationDto> myInvitations() {
        return service.myInvitations(CurrentUser.id());
    }

    @PostMapping("/{orgId}/invitations/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Aceptar mi invitación a la organización")
    public void accept(@PathVariable String orgId) {
        service.acceptInvitation(orgId, CurrentUser.id());
    }

    @PostMapping("/{orgId}/invitations/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Rechazar mi invitación a la organización")
    public void decline(@PathVariable String orgId) {
        service.declineInvitation(orgId, CurrentUser.id());
    }

    @GetMapping("/{orgId}")
    @Operation(summary = "Detalle de la organización (solo miembros)")
    public OrganizationDto get(@PathVariable String orgId) {
        return service.get(orgId, CurrentUser.id());
    }

    @PatchMapping("/{orgId}")
    @Operation(summary = "Editar la organización (permiso ORG_UPDATE)")
    public OrganizationDto update(@PathVariable String orgId, @Valid @RequestBody UpdateOrganizationRequest request) {
        return service.update(orgId, CurrentUser.id(), request);
    }

    @GetMapping("/{orgId}/roles")
    @Operation(summary = "Roles de la organización")
    public List<RoleDto> roles(@PathVariable String orgId) {
        return service.listRoles(orgId, CurrentUser.id());
    }

    @PostMapping("/{orgId}/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear un rol personalizado (plan Business)")
    public RoleDto createRole(@PathVariable String orgId, @Valid @RequestBody RoleRequest request) {
        return service.createRole(orgId, CurrentUser.id(), request);
    }

    @PutMapping("/{orgId}/roles/{roleId}")
    @Operation(summary = "Editar un rol personalizado")
    public RoleDto updateRole(@PathVariable String orgId, @PathVariable String roleId,
                              @Valid @RequestBody RoleRequest request) {
        return service.updateRole(orgId, CurrentUser.id(), roleId, request);
    }

    @DeleteMapping("/{orgId}/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un rol personalizado sin miembros")
    public void deleteRole(@PathVariable String orgId, @PathVariable String roleId) {
        service.deleteRole(orgId, CurrentUser.id(), roleId);
    }

    @GetMapping("/{orgId}/members")
    @Operation(summary = "Miembros de la organización (paginado)")
    public PageResponse<MemberDto> members(@PathVariable String orgId,
                                           @RequestParam(required = false) Integer page,
                                           @RequestParam(required = false) Integer size) {
        return service.listMembers(orgId, CurrentUser.id(), PageParams.of(page, size));
    }

    @PostMapping("/{orgId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Invitar a un usuario por email (permiso MEMBERS_INVITE)")
    public MemberDto invite(@PathVariable String orgId, @Valid @RequestBody InviteMemberRequest request) {
        return service.invite(orgId, CurrentUser.id(), request);
    }

    @PatchMapping("/{orgId}/members/{userId}")
    @Operation(summary = "Cambiar el rol de un miembro (permiso MEMBERS_MANAGE_ROLES)")
    public MemberDto changeRole(@PathVariable String orgId, @PathVariable String userId,
                                @Valid @RequestBody ChangeRoleRequest request) {
        return service.changeRole(orgId, CurrentUser.id(), userId, request);
    }

    @DeleteMapping("/{orgId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Expulsar a un miembro, o salir de la organización si userId es el propio")
    public void remove(@PathVariable String orgId, @PathVariable String userId) {
        service.removeMember(orgId, CurrentUser.id(), userId);
    }
}
