package com.devown.user;

import com.devown.user.model.UserStatus;
import com.devown.user.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmail(String email);

    Optional<User> findByGoogleId(String googleId);

    boolean existsByIdAndStatus(String id, UserStatus status);

    boolean existsByEmail(String email);
}
