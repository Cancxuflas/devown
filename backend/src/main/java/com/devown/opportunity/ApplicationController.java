package com.devown.opportunity;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.opportunity.dto.AcceptRequest;
import com.devown.opportunity.dto.ApplicationDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
@Tag(name = "Solicitudes e invitaciones")
public class ApplicationController {

    private final ApplicationService service;

    @GetMapping("/mine")
    @Operation(summary = "Solicitudes que he enviado e invitaciones que he recibido")
    public PageResponse<ApplicationDto> mine(@RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.mine(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/managed")
    @Operation(summary = "Solicitudes e invitaciones de las oportunidades que gestiono")
    public PageResponse<ApplicationDto> managed(@RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        return service.managed(CurrentUser.id(), PageParams.of(page, size));
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Aceptar (al aceptar una solicitud se pueden fijar las condiciones)")
    public ApplicationDto accept(@PathVariable String id, @Valid @RequestBody(required = false) AcceptRequest request) {
        return service.accept(CurrentUser.id(), id, request);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Rechazar")
    public ApplicationDto reject(@PathVariable String id) {
        return service.reject(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancelar una solicitud o invitación pendiente")
    public ApplicationDto cancel(@PathVariable String id) {
        return service.cancel(CurrentUser.id(), id);
    }
}
