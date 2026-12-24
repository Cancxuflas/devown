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

@Document("blocks")
@CompoundIndex(name = "block_unique", def = "{'blockerId': 1, 'blockedId': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Block {

    @Id
    private String id;
    private String blockerId;

    @Indexed
    private String blockedId;

    @CreatedDate
    private Instant createdAt;
}
