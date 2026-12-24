package com.devown.auth.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Token opaco de larga duración (refresh o recuperación de contraseña).
 * Solo se guarda su hash SHA-256: si la base de datos se filtra, los tokens no sirven.
 */
@Document("auth_tokens")
@Getter
@Setter
@NoArgsConstructor
public class AuthToken {

    @Id
    private String id;

    @Indexed
    private String userId;

    @Indexed(unique = true)
    private String tokenHash;

    private TokenType type;

    /** MongoDB borra el documento automáticamente al llegar esta fecha (índice TTL). */
    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    private boolean revoked;

    @CreatedDate
    private Instant createdAt;
}
