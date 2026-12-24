package com.devown.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Enlace al perfil en otro sitio, o solo el nombre de usuario. */
public record ConnectionRequest(@NotBlank @Size(max = 300) String url) {
}
