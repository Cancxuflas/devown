package com.devown.review;

import com.devown.review.model.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;

public interface ReviewRepository extends MongoRepository<Review, String> {

    List<Review> findByProjectId(String projectId);

    Page<Review> findByRecipientId(String recipientId, Pageable pageable);

    List<Review> findByRecipientIdAndProjectIdIn(String recipientId, Collection<String> projectIds);
}
