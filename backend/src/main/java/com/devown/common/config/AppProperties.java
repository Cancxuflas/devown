package com.devown.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Propiedades propias de la aplicación (prefijo "app" en application.properties).
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Auth auth, Cors cors, Files files) {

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
}
