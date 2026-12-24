package com.devown.opportunity;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.opportunity.dto.ApplicationDto;
import com.devown.opportunity.dto.ApplyRequest;
import com.devown.opportunity.dto.InviteRequest;
import com.devown.opportunity.dto.OpportunityDto;
import com.devown.opportunity.dto.OpportunityFilter;
import com.devown.opportunity.dto.OpportunityRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/opportunities")
@RequiredArgsConstructor
@Tag(name = "Oportunidades")
public class OpportunityController {

    private final OpportunityService service;
    private final ApplicationService applications;

    @GetMapping
    @Operation(summary = "Buscar y filtrar oportunidades abiertas (el filtro por presupuesto es del plan Pro). skill admite varias, separadas por comas: basta con que pida una. Con bestMatch, primero las que más encajan con mis habilidades")
    public PageResponse<OpportunityDto> search(@RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "") List<String> skill,
                                               @RequestParam(required = false) String sector,
                                               @RequestParam(required = false) Boolean remote,
                                               @RequestParam(required = false) Long minBudget,
                                               @RequestParam(required = false) Long maxBudget,
                                               @RequestParam(defaultValue = "false") boolean bestMatch,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer size) {
        return service.search(CurrentUser.id(), new OpportunityFilter(q, skill, sector, remote, minBudget, maxBudget),
                bestMatch, PageParams.of(page, size));
    }

    @GetMapping("/mine")
    @Operation(summary = "Oportunidades que gestiono")
    public PageResponse<OpportunityDto> mine(@RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.mine(CurrentUser.id(), PageParams.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publicar una oportunidad, a título personal o de una organización")
    public OpportunityDto create(@Valid @RequestBody OpportunityRequest request) {
        return service.create(CurrentUser.id(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de una oportunidad")
    public OpportunityDto get(@PathVariable String id) {
        return service.get(CurrentUser.id(), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar una oportunidad")
    public OpportunityDto update(@PathVariable String id, @Valid @RequestBody OpportunityRequest request) {
        return service.update(CurrentUser.id(), id, request);
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Cerrar una oportunidad")
    public OpportunityDto close(@PathVariable String id) {
        return service.close(CurrentUser.id(), id);
    }

    @GetMapping("/{id}/applications")
    @Operation(summary = "Solicitudes e invitaciones de una oportunidad que gestiono")
    public PageResponse<ApplicationDto> applications(@PathVariable String id,
                                                     @RequestParam(required = false) Integer page,
                                                     @RequestParam(required = false) Integer size) {
        return applications.ofOpportunity(CurrentUser.id(), id, PageParams.of(page, size));
    }

    @PostMapping("/{id}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Solicitar participar")
    public ApplicationDto apply(@PathVariable String id, @Valid @RequestBody ApplyRequest request) {
        return applications.apply(CurrentUser.id(), id, request);
    }

    @PostMapping("/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Invitar a un profesional")
    public ApplicationDto invite(@PathVariable String id, @Valid @RequestBody InviteRequest request) {
        return applications.invite(CurrentUser.id(), id, request);
    }
}
