package com.devown.plan;

import com.devown.common.security.CurrentUser;
import com.devown.organization.OrganizationService;
import com.devown.organization.dto.OrganizationDto;
import com.devown.organization.model.OrgPlan;
import com.devown.user.UserService;
import com.devown.user.dto.MeResponse;
import com.devown.user.model.UserPlan;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simulación de los planes: el cambio es inmediato y no se realiza ningún cobro. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Planes (simulados)")
public class PlanController {

    private final UserService users;
    private final OrganizationService organizations;

    public record UserPlanRequest(@NotNull UserPlan plan) {
    }

    public record OrgPlanRequest(@NotNull OrgPlan plan) {
    }

    @PutMapping("/users/me/plan")
    @Operation(summary = "Cambiar mi plan sin cobro")
    public MeResponse mine(@Valid @RequestBody UserPlanRequest request) {
        return users.changePlan(CurrentUser.id(), request.plan());
    }

    @PutMapping("/organizations/{orgId}/plan")
    @Operation(summary = "Cambiar el plan de la organización (solo propietario)")
    public OrganizationDto organization(@PathVariable String orgId, @Valid @RequestBody OrgPlanRequest request) {
        return organizations.changePlan(orgId, CurrentUser.id(), request.plan());
    }
}
