package com.devown.network;

import com.devown.network.model.Follow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface FollowRepository extends MongoRepository<Follow, String> {

    boolean existsByFollowerIdAndFollowedId(String followerId, String followedId);

    void deleteByFollowerIdAndFollowedId(String followerId, String followedId);

    Page<Follow> findByFollowerId(String followerId, Pageable pageable);

    Page<Follow> findByFollowedId(String followedId, Pageable pageable);

    List<Follow> findByFollowerId(String followerId);

    long countByFollowerId(String followerId);

    long countByFollowedId(String followedId);
}
