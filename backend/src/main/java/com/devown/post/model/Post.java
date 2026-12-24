package com.devown.post.model;

import com.devown.user.model.Visibility;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Document("posts")
@CompoundIndex(name = "author_date", def = "{'authorId': 1, 'createdAt': -1}")
@CompoundIndex(name = "public_date", def = "{'status': 1, 'visibility': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class Post {

    @Id
    private String id;
    private String authorId;
    private PostType type = PostType.UPDATE;
    private Visibility visibility = Visibility.PUBLIC;
    private ModerationStatus status = ModerationStatus.VISIBLE;
    private String content;
    private Set<String> likedBy = new HashSet<>();
    private long commentCount;

    @CreatedDate
    private Instant createdAt;
}
