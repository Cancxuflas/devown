package com.devown.auth;

import com.devown.auth.dto.AuthConfigResponse;
import com.devown.auth.dto.AuthResponse;
import com.devown.auth.dto.ForgotPasswordRequest;
import com.devown.auth.dto.GoogleLoginRequest;
import com.devown.auth.dto.LoginRequest;
import com.devown.auth.dto.RefreshRequest;
import com.devown.auth.dto.RegisterRequest;
import com.devown.auth.dto.ResetPasswordRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService service;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear cuenta")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @GetMapping("/config")
    @Operation(summary = "Opciones de acceso disponibles")
    public AuthConfigResponse config() {
        return service.config();
    }

    @PostMapping("/google")
    @Operation(summary = "Entrar o crear cuenta con Google")
    public AuthResponse google(@Valid @RequestBody GoogleLoginRequest request) {
        return service.google(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar tokens con el refresh token (rotación)")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return service.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar sesión (revoca el refresh token)")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        service.logout(request);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Solicitar recuperación de contraseña")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        service.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Establecer nueva contraseña con el token de recuperación")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        service.resetPassword(request);
    }
}
