package com.devown.auth.dto;

import com.devown.user.dto.MeResponse;

/**
 * accessToken: JWT corto, se envía en "Authorization: Bearer ...".
 * refreshToken: opaco y de un solo uso (rotación), sirve para pedir un nuevo par de tokens.
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        MeResponse user) {
}
