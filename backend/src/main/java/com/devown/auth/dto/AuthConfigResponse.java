package com.devown.auth.dto;

/** Datos públicos para la pantalla de acceso. googleClientId es null si no está configurado. */
public record AuthConfigResponse(String googleClientId) {
}
