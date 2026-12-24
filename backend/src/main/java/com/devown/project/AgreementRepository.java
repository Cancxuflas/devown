package com.devown.project;

import com.devown.project.model.Agreement;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface AgreementRepository extends MongoRepository<Agreement, String> {

    List<Agreement> findByProjectIdOrderByCreatedAtDesc(String projectId);

    List<Agreement> findByProjectIdAndUserIdOrderByVersionDesc(String projectId, String userId);

    Optional<Agreement> findByIdAndProjectId(String id, String projectId);
}
