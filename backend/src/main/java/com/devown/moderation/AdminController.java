package com.devown.moderation;

import com.devown.audit.AuditService;
import com.devown.audit.dto.AuditLogDto;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.moderation.dto.ModerationDtos.AdminUserDto;
import com.devown.moderation.dto.ModerationDtos.ReportDto;
import com.devown.moderation.dto.ModerationDtos.ResolveReportRequest;
import com.devown.moderation.dto.ModerationDtos.UserStatusRequest;
import com.devown.moderation.model.ReportStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administración de la plataforma")
public class AdminController {

    private final ModerationService service;
    private final AuditService audit;

    @GetMapping("/reports")
    @Operation(summary = "Denuncias por estado")
    public PageResponse<ReportDto> reports(@RequestParam(defaultValue = "OPEN") ReportStatus status,
                                           @RequestParam(required = false) Integer page,
                                           @RequestParam(required = false) Integer size) {
        return service.list(status, PageParams.of(page, size));
    }

    @PostMapping("/reports/{id}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Resolver o desestimar una denuncia")
    public void resolve(@PathVariable String id, @Valid @RequestBody ResolveReportRequest request) {
        service.resolve(CurrentUser.id(), id, request);
    }

    @GetMapping("/users")
    @Operation(summary = "Buscar cuentas")
    public PageResponse<AdminUserDto> users(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        return service.users(q, PageParams.of(page, size));
    }

    @PatchMapping("/users/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Suspender o reactivar una cuenta")
    public void status(@PathVariable String id, @Valid @RequestBody UserStatusRequest request) {
        service.changeStatus(CurrentUser.id(), id, request.status());
    }

    @GetMapping("/audit")
    @Operation(summary = "Registro de auditoría")
    public PageResponse<AuditLogDto> audit(@RequestParam(required = false) Integer page,
                                           @RequestParam(required = false) Integer size) {
        return audit.list(null, PageParams.of(page, size));
    }
}
