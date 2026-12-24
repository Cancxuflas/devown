package com.devown.opportunity;

import com.devown.opportunity.model.Opportunity;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface OpportunityRepository extends MongoRepository<Opportunity, String> {
}
