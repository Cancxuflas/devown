package com.devown.user.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Document("users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    private String id;

    /** Siempre en minúsculas. */
    @Indexed(unique = true)
    private String email;

    /** Null si la cuenta solo entra con Google. */
    private String passwordHash;

    /** Identificador de la cuenta de Google vinculada: no cambia aunque cambie su correo. */
    @Indexed(unique = true, sparse = true)
    private String googleId;

    /** Se ha demostrado que el correo es suyo, con Google o con un código enviado a él. */
    private boolean emailVerified;

    private String displayName;
    private String headline;
    private String bio;
    private String location;

    private List<String> skills = new ArrayList<>();
    private List<PortfolioLink> portfolio = new ArrayList<>();

    /** Enlaces a sus perfiles en otros sitios. Solo están los activados. */
    private Map<ConnectionType, String> connections = new EnumMap<>(ConnectionType.class);

    /** Referencia al PDF del currículum. */
    private String cvFileId;

    /** Referencia a la foto de perfil. Cambia con cada foto nueva. */
    private String avatarFileId;

    private Visibility profileVisibility = Visibility.PUBLIC;
    private Visibility cvVisibility = Visibility.CONTACTS;

    private PlatformRole role = PlatformRole.USER;
    private UserPlan plan = UserPlan.FREE;
    private UserStatus status = UserStatus.ACTIVE;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
