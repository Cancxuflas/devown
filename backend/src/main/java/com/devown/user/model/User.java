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
import java.util.List;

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

    private String passwordHash;

    private String displayName;
    private String headline;
    private String bio;
    private String location;

    private List<String> skills = new ArrayList<>();
    private List<PortfolioLink> portfolio = new ArrayList<>();

    /** Referencia al PDF del currículum. */
    private String cvFileId;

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
