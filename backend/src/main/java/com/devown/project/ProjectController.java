package com.devown.project;

import com.devown.audit.AuditService;
import com.devown.audit.dto.AuditLogDto;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.project.dto.ProjectDtos.AddMemberRequest;
import com.devown.project.dto.ProjectDtos.AgreementDto;
import com.devown.project.dto.ProjectDtos.AgreementRequest;
import com.devown.project.dto.ProjectDtos.CreateProjectRequest;
import com.devown.project.dto.ProjectDtos.ProjectDto;
import com.devown.project.dto.ProjectDtos.ProjectSummaryDto;
import com.devown.project.dto.ProjectDtos.UpdateMemberRequest;
import com.devown.project.dto.ProjectDtos.UpdateProjectRequest;
import com.devown.project.model.ProjectStatus;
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
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Tag(name = "Proyectos")
public class ProjectController {

    private final ProjectService service;
    private final AgreementService agreements;
    private final ProjectAccess access;
    private final AuditService audit;

    @GetMapping
    @Operation(summary = "Mis proyectos")
    public List<ProjectSummaryDto> mine(@RequestParam(required = false) ProjectStatus status) {
        return service.mine(CurrentUser.id(), status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear un proyecto sin oportunidad previa")
    public ProjectDto create(@Valid @RequestBody CreateProjectRequest request) {
        return service.create(CurrentUser.id(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Espacio del proyecto (solo miembros)")
    public ProjectDto get(@PathVariable String id) {
        return service.get(CurrentUser.id(), id);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Editar el proyecto")
    public ProjectDto update(@PathVariable String id, @Valid @RequestBody UpdateProjectRequest request) {
        return service.update(CurrentUser.id(), id, request);
    }

    @PostMapping("/{id}/finish")
    @Operation(summary = "Finalizar el proyecto (force = true para cerrar con tareas abiertas)")
    public ProjectDto finish(@PathVariable String id, @RequestParam(defaultValue = "false") boolean force) {
        return service.finish(CurrentUser.id(), id, force);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Incorporar a una persona, que deberá aceptar las condiciones")
    public ProjectDto invite(@PathVariable String id, @Valid @RequestBody AddMemberRequest request) {
        return service.invite(CurrentUser.id(), id, request);
    }

    @PatchMapping("/{id}/members/{userId}")
    @Operation(summary = "Cambiar la función o los permisos de un miembro")
    public ProjectDto updateMember(@PathVariable String id, @PathVariable String userId,
                                   @Valid @RequestBody UpdateMemberRequest request) {
        return service.updateMember(CurrentUser.id(), id, userId, request);
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Expulsar a un miembro o salir del proyecto")
    public void removeMember(@PathVariable String id, @PathVariable String userId) {
        service.removeMember(CurrentUser.id(), id, userId);
    }

    @GetMapping("/{id}/agreements")
    @Operation(summary = "Acuerdos: los míos, o todos si los gestiono")
    public List<AgreementDto> agreements(@PathVariable String id) {
        return agreements.list(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/agreements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Proponer nuevas condiciones (requieren nueva aceptación)")
    public List<AgreementDto> propose(@PathVariable String id, @Valid @RequestBody AgreementRequest request) {
        return agreements.proposeChange(CurrentUser.id(), id, request);
    }

    @PostMapping("/{id}/agreements/{agreementId}/accept")
    @Operation(summary = "Aceptar condiciones")
    public List<AgreementDto> accept(@PathVariable String id, @PathVariable String agreementId) {
        return agreements.respond(CurrentUser.id(), id, agreementId, true);
    }

    @PostMapping("/{id}/agreements/{agreementId}/reject")
    @Operation(summary = "Rechazar condiciones (si son las iniciales, se sale del proyecto)")
    public List<AgreementDto> reject(@PathVariable String id, @PathVariable String agreementId) {
        return agreements.respond(CurrentUser.id(), id, agreementId, false);
    }

    @GetMapping("/{id}/activity")
    @Operation(summary = "Actividad del proyecto (paginada)")
    public PageResponse<AuditLogDto> activity(@PathVariable String id,
                                              @RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        access.requireActive(id, CurrentUser.id());
        return audit.list(id, PageParams.of(page, size));
    }
}
