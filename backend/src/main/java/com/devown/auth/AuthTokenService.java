package com.devown.auth;

import com.devown.auth.model.AuthToken;
import com.devown.auth.model.TokenType;
import com.devown.common.config.AppProperties;
import com.devown.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Emisión y consumo de tokens opacos (refresh y recuperación de contraseña).
 */
@Service
@RequiredArgsConstructor
public class AuthTokenService {

    private final AuthTokenRepository repository;
    private final MongoTemplate mongo;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    public String issueRefresh(String userId) {
        return issue(userId, TokenType.REFRESH,
                Instant.now().plus(props.jwt().refreshDays(), ChronoUnit.DAYS));
    }

    /** Ya se ha pedido un código en el último minuto: evita que se use para llenar de correos a alguien. */
    public boolean resetRequestedRecently(String userId) {
        return mongo.exists(Query.query(Criteria.where("userId").is(userId)
                .and("type").is(TokenType.PASSWORD_RESET)
                .and("createdAt").gt(Instant.now().minus(1, ChronoUnit.MINUTES))), AuthToken.class);
    }

    public String issuePasswordReset(String userId) {
        return issue(userId, TokenType.PASSWORD_RESET,
                Instant.now().plus(props.jwt().resetMinutes(), ChronoUnit.MINUTES));
    }

    /**
     * Consume un token de forma atómica (solo una petición puede usarlo).
     * Si se reutiliza un refresh token ya usado, se asume robo y se cierran todas las sesiones del usuario.
     */
    public AuthToken consume(String rawToken, TokenType type) {
        String hash = hash(rawToken);
        Query query = Query.query(Criteria.where("tokenHash").is(hash)
                .and("type").is(type)
                .and("revoked").is(false));
        AuthToken token = mongo.findAndModify(query, new Update().set("revoked", true), AuthToken.class);

        if (token == null) {
            if (type == TokenType.REFRESH) {
                repository.findByTokenHashAndType(hash, type)
                        .ifPresent(reused -> revokeAllRefresh(reused.getUserId()));
            }
            throw invalid(type);
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw invalid(type);
        }
        return token;
    }

    /** Cierre de sesión: idempotente, no falla si el token no existe. */
    public void revoke(String rawToken, TokenType type) {
        Query query = Query.query(Criteria.where("tokenHash").is(hash(rawToken)).and("type").is(type));
        mongo.updateFirst(query, new Update().set("revoked", true), AuthToken.class);
    }

    public void revokeAllRefresh(String userId) {
        Query query = Query.query(Criteria.where("userId").is(userId)
                .and("type").is(TokenType.REFRESH)
                .and("revoked").is(false));
        mongo.updateMulti(query, new Update().set("revoked", true), AuthToken.class);
    }

    private String issue(String userId, TokenType type, Instant expiresAt) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        AuthToken token = new AuthToken();
        token.setUserId(userId);
        token.setType(type);
        token.setTokenHash(hash(raw));
        token.setExpiresAt(expiresAt);
        repository.save(token);
        return raw;
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static ApiException invalid(TokenType type) {
        return type == TokenType.REFRESH
                ? ApiException.unauthorized("INVALID_REFRESH_TOKEN", "La sesión ha caducado, inicia sesión de nuevo")
                : ApiException.badRequest("INVALID_RESET_TOKEN", "El enlace de recuperación no es válido o ha caducado");
    }
}
