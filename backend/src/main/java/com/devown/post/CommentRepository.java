package com.devown.post;

import com.devown.post.model.Comment;
import com.devown.post.model.ModerationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;

public interface CommentRepository extends MongoRepository<Comment, String> {

    Page<Comment> findByPostIdAndStatusAndAuthorIdNotIn(String postId, ModerationStatus status,
                                                        Collection<String> excluded, Pageable pageable);

    void deleteByPostId(String postId);
}
