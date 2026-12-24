package com.devown.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Token de acceso que entrega la ventana de Google al elegir la cuenta. */
public record GoogleLoginRequest(@NotBlank String accessToken) {
}
