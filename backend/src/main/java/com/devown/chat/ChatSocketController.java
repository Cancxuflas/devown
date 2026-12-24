package com.devown.chat;

import com.devown.chat.dto.ChatDtos.SocketError;
import com.devown.chat.dto.ChatDtos.SocketMessage;
import com.devown.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatSocketController {

    private final ChatService service;

    @MessageMapping("/chat.send")
    public void send(@Payload SocketMessage message, Principal principal) {
        if (message.conversationId() == null) {
            throw ApiException.badRequest("INVALID_MESSAGE", "Falta la conversación");
        }
        service.send(principal.getName(), message.conversationId(), message.content());
    }

    @MessageExceptionHandler
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public SocketError onError(Exception e) {
        if (e instanceof ApiException api) {
            return new SocketError(api.getCode(), api.getMessage());
        }
        log.warn("Mensaje WebSocket no válido", e);
        return new SocketError("INVALID_MESSAGE", "No se ha podido enviar el mensaje");
    }
}
