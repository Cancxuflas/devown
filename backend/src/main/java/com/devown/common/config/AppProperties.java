package com.devown.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Propiedades propias de la aplicación (prefijo "app" en application.properties).
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Auth auth, Cors cors, Files files, Mail mail, Google google) {

    public AppProperties {
        if (mail == null) {
            mail = new Mail(null, null);
        }
        if (google == null) {
            google = new Google(null);
        }
    }

    public record Jwt(String secret, String issuer, int accessMinutes, int refreshDays, int resetMinutes) {
    }

    public record Auth(boolean logResetToken) {
    }

    public record Cors(List<String> allowedOrigins) {
        public Cors {
            if (allowedOrigins == null) {
                allowedOrigins = List.of();
            }
        }
    }

    public record Files(String storagePath) {
    }

    /** Sin remitente no se envían correos. */
    public record Mail(String from, String webUrl) {
        public boolean enabled() {
            return from != null && !from.isBlank();
        }
    }

    /** Sin identificador de cliente no se puede entrar con Google. */
    public record Google(String clientId) {
        public boolean enabled() {
            return clientId != null && !clientId.isBlank();
        }
    }
}
