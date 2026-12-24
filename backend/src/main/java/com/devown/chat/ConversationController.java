package com.devown.chat;

import com.devown.chat.dto.ChatDtos.ConversationDto;
import com.devown.chat.dto.ChatDtos.MessageDto;
import com.devown.chat.dto.ChatDtos.MessageRequest;
import com.devown.chat.dto.ChatDtos.StartConversationRequest;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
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

@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
@Tag(name = "Mensajes")
public class ConversationController {

    private final ChatService service;

    @GetMapping
    @Operation(summary = "Mis conversaciones")
    public PageResponse<ConversationDto> list(@RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        return service.list(CurrentUser.id(), PageParams.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Escribir a una persona (crea una solicitud si no es contacto)")
    public ConversationDto start(@Valid @RequestBody StartConversationRequest request) {
        return service.start(CurrentUser.id(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de una conversación")
    public ConversationDto get(@PathVariable String id) {
        return service.get(CurrentUser.id(), id);
    }

    @GetMapping("/{id}/messages")
    @Operation(summary = "Mensajes, del más reciente al más antiguo")
    public PageResponse<MessageDto> messages(@PathVariable String id,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.messages(CurrentUser.id(), id, PageParams.of(page, size));
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enviar un mensaje (alternativa a /app/chat.send por WebSocket)")
    public MessageDto send(@PathVariable String id, @Valid @RequestBody MessageRequest request) {
        return service.send(CurrentUser.id(), id, request.content());
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar como leída")
    public void read(@PathVariable String id) {
        service.markRead(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Aceptar una solicitud de mensaje")
    public ConversationDto accept(@PathVariable String id) {
        return service.respond(CurrentUser.id(), id, true);
    }

    @PostMapping("/{id}/decline")
    @Operation(summary = "Rechazar una solicitud de mensaje")
    public ConversationDto decline(@PathVariable String id) {
        return service.respond(CurrentUser.id(), id, false);
    }
}
