package com.devown.chat;

import com.devown.chat.model.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

    Optional<Conversation> findByKey(String key);

    Page<Conversation> findByParticipantIds(String userId, Pageable pageable);
}
