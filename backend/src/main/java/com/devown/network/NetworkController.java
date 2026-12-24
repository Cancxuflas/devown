package com.devown.network;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.network.dto.ContactRequestDto;
import com.devown.network.dto.RelationDto;
import com.devown.user.dto.PersonDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/network")
@RequiredArgsConstructor
@Tag(name = "Red profesional")
public class NetworkController {

    private final NetworkService service;

    @GetMapping("/users/{userId}")
    @Operation(summary = "Mi relación con otro usuario")
    public RelationDto relation(@PathVariable String userId) {
        return service.relation(CurrentUser.id(), userId);
    }

    @PostMapping("/follows/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Seguir")
    public void follow(@PathVariable String userId) {
        service.follow(CurrentUser.id(), userId);
    }

    @DeleteMapping("/follows/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Dejar de seguir")
    public void unfollow(@PathVariable String userId) {
        service.unfollow(CurrentUser.id(), userId);
    }

    @GetMapping("/following")
    @Operation(summary = "Usuarios a los que sigo")
    public PageResponse<PersonDto> following(@RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.following(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/followers")
    @Operation(summary = "Mis seguidores")
    public PageResponse<PersonDto> followers(@RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.followers(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/contacts")
    @Operation(summary = "Mis contactos")
    public PageResponse<PersonDto> contacts(@RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        return service.contacts(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/contact-requests")
    @Operation(summary = "Solicitudes de contacto pendientes, enviadas y recibidas")
    public List<ContactRequestDto> contactRequests() {
        return service.contactRequests(CurrentUser.id());
    }

    @PostMapping("/contacts/{userId}")
    @Operation(summary = "Solicitar contacto")
    public RelationDto requestContact(@PathVariable String userId) {
        return service.requestContact(CurrentUser.id(), userId);
    }

    @PostMapping("/contacts/{userId}/accept")
    @Operation(summary = "Aceptar una solicitud de contacto")
    public RelationDto acceptContact(@PathVariable String userId) {
        return service.acceptContact(CurrentUser.id(), userId);
    }

    @DeleteMapping("/contacts/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Rechazar, cancelar o eliminar un contacto")
    public void removeContact(@PathVariable String userId) {
        service.removeContact(CurrentUser.id(), userId);
    }

    @GetMapping("/blocks")
    @Operation(summary = "Usuarios que he bloqueado")
    public List<PersonDto> blocked() {
        return service.blocked(CurrentUser.id());
    }

    @PostMapping("/blocks/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Bloquear")
    public void block(@PathVariable String userId) {
        service.block(CurrentUser.id(), userId);
    }

    @DeleteMapping("/blocks/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desbloquear")
    public void unblock(@PathVariable String userId) {
        service.unblock(CurrentUser.id(), userId);
    }
}
