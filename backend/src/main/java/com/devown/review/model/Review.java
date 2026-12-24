package com.devown.review.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("reviews")
@CompoundIndex(name = "review_unique", def = "{'projectId': 1, 'authorId': 1, 'recipientId': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Review {

    @Id
    private String id;
    private String projectId;
    private String authorId;

    @Indexed
    private String recipientId;

    /** De 1 a 5. */
    private int score;
    private String comment;

    @CreatedDate
    private Instant createdAt;
}
