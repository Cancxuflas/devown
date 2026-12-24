package com.devown.network.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Relación dirigida: seguir a alguien no da acceso a sus datos privados. */
@Document("follows")
@CompoundIndex(name = "follow_unique", def = "{'followerId': 1, 'followedId': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Follow {

    @Id
    private String id;
    private String followerId;

    @Indexed
    private String followedId;

    @CreatedDate
    private Instant createdAt;
}
