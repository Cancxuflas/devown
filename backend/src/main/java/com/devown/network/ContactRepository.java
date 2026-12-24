package com.devown.network;

import com.devown.network.model.Contact;
import com.devown.network.model.ContactStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ContactRepository extends MongoRepository<Contact, String> {

    Optional<Contact> findByUserAAndUserB(String userA, String userB);

    @Query("{ 'status': ?1, '$or': [ { 'userA': ?0 }, { 'userB': ?0 } ] }")
    List<Contact> findOf(String userId, ContactStatus status);

    @Query("{ 'status': ?1, '$or': [ { 'userA': ?0 }, { 'userB': ?0 } ] }")
    Page<Contact> findOf(String userId, ContactStatus status, Pageable pageable);
}
