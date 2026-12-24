package com.devown.common.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Instant;

/**
 * Escribe errores JSON desde los filtros de seguridad (fuera de los controladores).
 * Los mensajes son fijos, por eso no hace falta escapar contenido de usuario.
 */
final class ErrorJsonWriter {

    private ErrorJsonWriter() {
    }

    static void write(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\","
                + "\"status\":" + status + ","
                + "\"error\":\"" + code + "\","
                + "\"message\":\"" + message + "\"}");
    }
}
