package com.devown.common.exception;

import java.time.Instant;
import java.util.List;

/**
 * Formato único de error de la API.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldViolation> details) {

    public record FieldViolation(String field, String message) {
    }
}
