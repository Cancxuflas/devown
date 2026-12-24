package com.devown.project;

import com.devown.project.model.Deliverable;
import com.devown.project.model.DeliverableState;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface DeliverableRepository extends MongoRepository<Deliverable, String> {

    List<Deliverable> findByProjectIdOrderByCreatedAtDesc(String projectId);

    Optional<Deliverable> findByIdAndProjectId(String id, String projectId);

    boolean existsByProjectIdAndState(String projectId, DeliverableState state);
}
