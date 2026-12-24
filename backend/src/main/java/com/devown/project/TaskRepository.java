package com.devown.project;

import com.devown.project.model.Task;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends MongoRepository<Task, String> {

    List<Task> findByProjectIdOrderByCreatedAt(String projectId);

    Optional<Task> findByIdAndProjectId(String id, String projectId);

    List<Task> findByProjectIdIn(Collection<String> projectIds);
}
