package com.axora.gestion.repository;

import com.axora.gestion.entity.Invitation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository
        extends JpaRepository<Invitation, UUID> {

    Optional<Invitation> findByTokenHash(String tokenHash);

    List<Invitation> findAllByOrganizationId(UUID organizationId);

    List<Invitation> findAllByEmailIgnoreCase(String email);

    boolean existsByTokenHash(String tokenHash);

    boolean existsByOrganizationIdAndEmailAndStatus(
            UUID organizationId,
            String email,
            String status
    );
}