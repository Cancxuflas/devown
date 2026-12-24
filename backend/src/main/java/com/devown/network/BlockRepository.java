package com.devown.network;

import com.devown.network.model.Block;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface BlockRepository extends MongoRepository<Block, String> {

    @Query("{ '$or': [ { 'blockerId': ?0 }, { 'blockedId': ?0 } ] }")
    List<Block> findInvolving(String userId);

    boolean existsByBlockerIdAndBlockedId(String blockerId, String blockedId);

    void deleteByBlockerIdAndBlockedId(String blockerId, String blockedId);

    List<Block> findByBlockerId(String blockerId);
}
