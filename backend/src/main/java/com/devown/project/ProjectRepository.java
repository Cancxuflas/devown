package com.devown.project;

import com.devown.project.model.Project;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ProjectRepository extends MongoRepository<Project, String> {

    Optional<Project> findByOpportunityId(String opportunityId);
}
