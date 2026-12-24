package com.devown.user.dto;

/** Datos mínimos para mostrar a una persona en listas, publicaciones y mensajes. */
public record PersonDto(String id, String displayName, String headline, String avatarId) {
}
