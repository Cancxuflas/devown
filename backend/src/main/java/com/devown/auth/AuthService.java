package com.devown.auth;

import com.devown.auth.dto.AuthResponse;
import com.devown.auth.dto.ForgotPasswordRequest;
import com.devown.auth.dto.LoginRequest;
import com.devown.auth.dto.RefreshRequest;
import com.devown.auth.dto.RegisterRequest;
import com.devown.auth.dto.ResetPasswordRequest;
import com.devown.auth.model.AuthToken;
import com.devown.auth.model.TokenType;
import com.devown.common.config.AppProperties;
import com.devown.common.exception.ApiException;
import com.devown.user.UserMapper;
import com.devown.user.UserRepository;
import com.devown.user.model.User;
import com.devown.user.model.UserStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Slf4j
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuthTokenService tokens;
    private final AppProperties props;
    /** Hash falso para que login con email inexistente tarde lo mismo que con email real. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       AuthTokenService tokens, AppProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.tokens = tokens;
        this.props = props;
        this.dummyHash = encoder.encode("devown-dummy-password");
    }

    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw emailInUse();
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(req.password()));
        user.setDisplayName(req.displayName().trim());
        try {
            user = users.save(user);
        } catch (DuplicateKeyException e) {
            throw emailInUse();
        }
        return issue(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(normalize(req.email())).orElse(null);
        boolean passwordOk = encoder.matches(req.password(), user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !passwordOk || user.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Email o contraseña incorrectos");
        }
        return issue(user);
    }

    /** Rotación: el refresh token usado deja de valer y se entrega uno nuevo. */
    public AuthResponse refresh(RefreshRequest req) {
        AuthToken old = tokens.consume(req.refreshToken(), TokenType.REFRESH);
        User user = users.findById(old.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN",
                        "La sesión ha caducado, inicia sesión de nuevo"));
        return issue(user);
    }

    public void logout(RefreshRequest req) {
        tokens.revoke(req.refreshToken(), TokenType.REFRESH);
    }

    /** Responde igual exista o no el email, para no revelar qué cuentas existen. */
    public void forgotPassword(ForgotPasswordRequest req) {
        String email = normalize(req.email());
        users.findByEmail(email)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(u -> {
                    String token = tokens.issuePasswordReset(u.getId());
                    // Sin servicio de correo todavía: en desarrollo el token se escribe en el log.
                    if (props.auth().logResetToken()) {
                        log.info("[DEV] Token de recuperación para {}: {}", email, token);
                    }
                });
    }

    public void resetPassword(ResetPasswordRequest req) {
        AuthToken token = tokens.consume(req.token(), TokenType.PASSWORD_RESET);
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> ApiException.badRequest("INVALID_RESET_TOKEN",
                        "El enlace de recuperación no es válido o ha caducado"));
        user.setPasswordHash(encoder.encode(req.newPassword()));
        users.save(user);
        tokens.revokeAllRefresh(user.getId()); // cierra todas las sesiones abiertas
    }

    private AuthResponse issue(User user) {
        return new AuthResponse(
                jwt.createAccessToken(user),
                tokens.issueRefresh(user.getId()),
                "Bearer",
                jwt.accessTtlSeconds(),
                UserMapper.toMe(user));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailInUse() {
        return ApiException.conflict("EMAIL_IN_USE", "Ya existe una cuenta con ese email");
    }
}
