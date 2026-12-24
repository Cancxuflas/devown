package com.devown.auth;

import com.devown.auth.model.AuthToken;
import com.devown.auth.model.TokenType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface AuthTokenRepository extends MongoRepository<AuthToken, String> {

    Optional<AuthToken> findByTokenHashAndType(String tokenHash, TokenType type);
}
