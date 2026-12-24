package com.devown.organization;

import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MembershipRepository extends MongoRepository<Membership, String> {

    Optional<Membership> findByOrganizationIdAndUserId(String organizationId, String userId);

    List<Membership> findByUserIdAndStatus(String userId, MembershipStatus status);

    Page<Membership> findByOrganizationIdAndStatusIn(String organizationId,
                                                     Collection<MembershipStatus> statuses,
                                                     Pageable pageable);

    boolean existsByRoleIdAndStatusIn(String roleId, Collection<MembershipStatus> statuses);

    void deleteByOrganizationId(String organizationId);
}
