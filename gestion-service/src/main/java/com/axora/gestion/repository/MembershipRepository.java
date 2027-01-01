package com.axora.gestion.repository;

import com.axora.gestion.entity.Membership;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository
        extends JpaRepository<Membership, UUID> {

    List<Membership> findAllByOrganizationId(UUID organizationId);

    List<Membership> findAllByUserId(UUID userId);

    Optional<Membership> findByUserIdAndOrganizationId(
            UUID userId,
            UUID organizationId
    );

    boolean existsByUserIdAndOrganizationId(
            UUID userId,
            UUID organizationId
    );

    boolean existsByUserIdAndOrganizationIdAndStatus(
            UUID userId,
            UUID organizationId,
            String status
    );
}