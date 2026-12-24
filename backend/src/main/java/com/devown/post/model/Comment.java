package com.devown.post.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("comments")
@CompoundIndex(name = "post_date", def = "{'postId': 1, 'createdAt': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Comment {

    @Id
    private String id;
    private String postId;
    private String authorId;
    private String content;
    private ModerationStatus status = ModerationStatus.VISIBLE;

    @CreatedDate
    private Instant createdAt;
}
