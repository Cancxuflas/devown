package com.devown.organization;

import com.devown.organization.model.Role;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends MongoRepository<Role, String> {

    List<Role> findByOrganizationId(String organizationId);

    Optional<Role> findByIdAndOrganizationId(String id, String organizationId);

    void deleteByOrganizationId(String organizationId);
}
