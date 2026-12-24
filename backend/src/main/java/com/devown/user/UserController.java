package com.devown.user;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.user.dto.ConnectionRequest;
import com.devown.user.dto.MeResponse;
import com.devown.user.dto.ProfileResponse;
import com.devown.user.dto.RepositoryDto;
import com.devown.user.dto.UpdateProfileRequest;
import com.devown.user.model.ConnectionType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Usuarios y perfiles")
public class UserController {

    private final UserService service;
    private final GithubService github;

    @GetMapping("/me")
    @Operation(summary = "Mi perfil completo")
    public MeResponse me() {
        return service.me(CurrentUser.id());
    }

    @PatchMapping("/me")
    @Operation(summary = "Editar mi perfil (parcial)")
    public MeResponse updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return service.updateMe(CurrentUser.id(), request);
    }

    @PutMapping("/me/connections/{type}")
    @Operation(summary = "Activar o cambiar el enlace a mi perfil en otro sitio")
    public MeResponse setConnection(@PathVariable ConnectionType type, @Valid @RequestBody ConnectionRequest request) {
        return service.setConnection(CurrentUser.id(), type, request.url());
    }

    @DeleteMapping("/me/connections/{type}")
    @Operation(summary = "Quitar el enlace a mi perfil en otro sitio")
    public MeResponse removeConnection(@PathVariable ConnectionType type) {
        return service.removeConnection(CurrentUser.id(), type);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver el perfil de otro usuario (según su visibilidad)")
    public ProfileResponse profile(@PathVariable String id) {
        return service.getProfile(id, CurrentUser.id());
    }

    @GetMapping("/{id}/github")
    @Operation(summary = "Repositorios destacados de GitHub, si lo tiene conectado")
    public List<RepositoryDto> github(@PathVariable String id) {
        return github.repositories(id, CurrentUser.id());
    }

    @GetMapping
    @Operation(summary = "Buscar profesionales por nombre/titular y habilidades (varias separadas por comas: debe tenerlas todas)")
    public PageResponse<ProfileResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "") List<String> skill,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.search(CurrentUser.id(), q, skill, PageParams.of(page, size));
    }
}
