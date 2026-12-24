package com.devown.auth;

import com.devown.auth.GoogleTokenVerifier.GoogleUser;
import com.devown.auth.dto.AuthConfigResponse;
import com.devown.auth.dto.AuthResponse;
import com.devown.auth.dto.ForgotPasswordRequest;
import com.devown.auth.dto.GoogleLoginRequest;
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
    private final ResetMailService mail;
    private final GoogleTokenVerifier google;
    /** Hash falso para que login con email inexistente tarde lo mismo que con email real. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       AuthTokenService tokens, AppProperties props, ResetMailService mail, GoogleTokenVerifier google) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.tokens = tokens;
        this.props = props;
        this.mail = mail;
        this.google = google;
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
        boolean hasPassword = user != null && user.getPasswordHash() != null; // las cuentas de Google pueden no tener
        boolean passwordOk = encoder.matches(req.password(), hasPassword ? user.getPasswordHash() : dummyHash);
        if (!hasPassword || !passwordOk || user.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Email o contraseña incorrectos");
        }
        return issue(user);
    }

    public AuthConfigResponse config() {
        return new AuthConfigResponse(props.google().enabled() ? props.google().clientId() : null);
    }

    /** Entra con Google. La primera vez vincula la cuenta que ya tenga ese correo o crea una nueva. */
    public AuthResponse google(GoogleLoginRequest req) {
        GoogleUser g = google.verify(req.accessToken());
        User user = users.findByGoogleId(g.id()).orElse(null);
        if (user == null) {
            String email = normalize(g.email());
            User existing = users.findByEmail(email).orElse(null);
            try {
                user = existing != null ? link(existing, g) : users.save(newGoogleUser(g, email));
            } catch (DuplicateKeyException e) {
                throw emailInUse();
            }
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.unauthorized("ACCOUNT_DISABLED", "Esta cuenta no está activa");
        }
        return issue(user);
    }

    private User link(User user, GoogleUser g) {
        if (!g.ownsEmail() || user.getGoogleId() != null) {
            throw ApiException.conflict("EMAIL_IN_USE", "Ya existe una cuenta con ese email. Entra con tu contraseña");
        }
        if (!user.isEmailVerified()) {
            // Cualquiera pudo registrarse con este correo: solo se queda dentro quien demuestra que es suyo.
            user.setPasswordHash(null);
            tokens.revokeAllRefresh(user.getId());
        }
        user.setGoogleId(g.id());
        user.setEmailVerified(true);
        return users.save(user);
    }

    private static User newGoogleUser(GoogleUser g, String email) {
        String name = g.name() == null || g.name().isBlank() ? email.substring(0, email.indexOf('@')) : g.name().trim();
        User user = new User();
        user.setEmail(email);
        user.setGoogleId(g.id());
        user.setEmailVerified(true);
        user.setDisplayName(name.length() > 80 ? name.substring(0, 80) : name);
        return user;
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
                .filter(u -> !tokens.resetRequestedRecently(u.getId()))
                .ifPresent(u -> {
                    String token = tokens.issuePasswordReset(u.getId());
                    mail.send(email, u.getDisplayName(), token);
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
        user.setEmailVerified(true); // el código solo llega a su correo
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
