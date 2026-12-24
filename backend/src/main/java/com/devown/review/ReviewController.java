package com.devown.review;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.review.dto.ReviewDtos.CollaboratorDto;
import com.devown.review.dto.ReviewDtos.HistoryItemDto;
import com.devown.review.dto.ReviewDtos.MyStatsDto;
import com.devown.review.dto.ReviewDtos.ProfileStatsDto;
import com.devown.review.dto.ReviewDtos.ReviewDto;
import com.devown.review.dto.ReviewDtos.ReviewRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Historial y valoraciones")
public class ReviewController {

    private final ReviewService service;

    @GetMapping("/projects/{projectId}/reviews")
    @Operation(summary = "Valoraciones de un proyecto")
    public List<ReviewDto> ofProject(@PathVariable String projectId) {
        return service.ofProject(CurrentUser.id(), projectId);
    }

    @PostMapping("/projects/{projectId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Valorar a un antiguo colaborador (proyecto finalizado)")
    public ReviewDto create(@PathVariable String projectId, @Valid @RequestBody ReviewRequest request) {
        return service.create(CurrentUser.id(), projectId, request);
    }

    @GetMapping("/users/{userId}/reviews")
    @Operation(summary = "Valoraciones recibidas")
    public PageResponse<ReviewDto> ofUser(@PathVariable String userId,
                                          @RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer size) {
        return service.ofUser(CurrentUser.id(), userId, PageParams.of(page, size));
    }

    @GetMapping("/users/{userId}/history")
    @Operation(summary = "Historial de colaboraciones registradas en Devown")
    public PageResponse<HistoryItemDto> history(@PathVariable String userId,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        return service.history(CurrentUser.id(), userId, PageParams.of(page, size));
    }

    @GetMapping("/users/{userId}/stats")
    @Operation(summary = "Resumen público: seguidores, proyectos y nota media")
    public ProfileStatsDto stats(@PathVariable String userId) {
        return service.stats(CurrentUser.id(), userId);
    }

    @GetMapping("/collaborators")
    @Operation(summary = "Antiguos colaboradores")
    public List<CollaboratorDto> collaborators() {
        return service.collaborators(CurrentUser.id());
    }

    @GetMapping("/stats/me")
    @Operation(summary = "Mis estadísticas (plan Pro)")
    public MyStatsDto myStats() {
        return service.myStats(CurrentUser.id());
    }
}
