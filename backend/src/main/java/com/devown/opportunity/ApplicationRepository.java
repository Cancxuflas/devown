package com.devown.opportunity;

import com.devown.opportunity.model.Application;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.Optional;

public interface ApplicationRepository extends MongoRepository<Application, String> {

    Page<Application> findByUserId(String userId, Pageable pageable);

    Page<Application> findByOpportunityId(String opportunityId, Pageable pageable);

    Page<Application> findByOpportunityIdIn(Collection<String> opportunityIds, Pageable pageable);

    Optional<Application> findByActiveKey(String activeKey);
}
