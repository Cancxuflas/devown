package com.devown.chat.config;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Autenticación y autorización de WebSocket: exige un JWT válido al conectar, lo vuelve a comprobar en cada
 * envío o suscripción y solo permite las colas del propio usuario y los destinos de la aplicación.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private final JwtDecoder decoder;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // latidos
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new MessagingException("Autenticación requerida");
            }
            Jwt jwt = decode(header.substring(7));
            accessor.setUser(new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject()));
        } else if (command == StompCommand.SUBSCRIBE || command == StompCommand.SEND) {
            if (!(accessor.getUser() instanceof JwtAuthenticationToken auth)) {
                throw new MessagingException("Autenticación requerida");
            }
            decode(auth.getToken().getTokenValue());
            String destination = accessor.getDestination();
            String allowed = command == StompCommand.SUBSCRIBE ? "/user/queue/" : "/app/";
            if (destination == null || !destination.startsWith(allowed)) {
                throw new MessagingException("Destino no permitido");
            }
        }
        return message;
    }

    private Jwt decode(String token) {
        try {
            return decoder.decode(token);
        } catch (JwtException e) {
            throw new MessagingException("La sesión ha caducado");
        }
    }
}
