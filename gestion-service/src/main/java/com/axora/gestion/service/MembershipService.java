package com.axora.gestion.service;

import com.axora.gestion.dto.membership.MembershipResponse;
import com.axora.gestion.entity.Membership;
import com.axora.gestion.entity.Organization;
import com.axora.gestion.repository.MembershipRepository;
import com.axora.gestion.repository.OrganizationRepository;
import com.axora.gestion.response.CustomResponseException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class MembershipService {

    private final MembershipRepository membershipRepository;
    private final OrganizationRepository organizationRepository;

    public MembershipResponse create(UUID organizationId, UUID userId, String role, UUID authenticatedUserId) {

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
        );

        // Authorization: require OWNER or ADMIN in the organization
        requireOwnerOrAdmin(organizationId, authenticatedUserId);

        if (membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId)) {
            throw CustomResponseException.resourceAlreadyExists(
                    "User is already a member of this organization"
            );
        }

        Membership membership = new Membership();

        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole(role);
        membership.setStatus("ACTIVE");
        membership.setJoinedAt(Instant.now());

        return toResponse(membershipRepository.save(membership));
    }

    @Transactional(readOnly = true)
    public Membership findById(UUID id) {

        return membershipRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Membership not found"
                        )
                );
    }

    @Transactional(readOnly = true)
    public List<Membership> findAllByOrganization(UUID organizationId) {

        if (!organizationRepository.existsById(organizationId)) {
            throw CustomResponseException.resourceNotFound(
                    "Organization not found"
            );
        }

        return membershipRepository.findAllByOrganizationId(organizationId);
    }

    @Transactional(readOnly = true)
    public List<Membership> findAllByUser(UUID userId) {

        return membershipRepository.findAllByUserId(userId);
    }

    public MembershipResponse updateRole(UUID id, String role, UUID authenticatedUserId) {

        Membership membership = findById(id);

        // Authorization: require OWNER or ADMIN in the organization
        requireOwnerOrAdmin(membership.getOrganization().getId(), authenticatedUserId);

        membership.setRole(role);

        return toResponse(membershipRepository.save(membership));
    }

    public Membership updateStatus(UUID id, String status, UUID authenticatedUserId) {

        Membership membership = findById(id);

        // Authorization: require OWNER or ADMIN in the organization
        requireOwnerOrAdmin(membership.getOrganization().getId(), authenticatedUserId);

        membership.setStatus(status);

        return membershipRepository.save(membership);
    }

    public void delete(UUID id, UUID authenticatedUserId) {

        Membership membership = findById(id);

        // Authorization: require OWNER in the organization
        // (or the user removing themselves)
        UUID membershipUserId = membership.getUserId();
        if (!membershipUserId.equals(authenticatedUserId)) {
            requireOwner(membership.getOrganization().getId(), authenticatedUserId);
        }

        membershipRepository.delete(membership);
    }

    // =========================
    // AUTHORIZATION HELPERS
    // =========================

    private Membership getMembershipOrThrow(UUID userId, UUID organizationId) {
        return membershipRepository.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> CustomResponseException.forbidden(
                        "You are not a member of this organization"
                ));
    }

    private boolean isGlobalAdmin(String role) {
        return role != null && (
                role.equals("ADMIN") ||
                role.equals("COMPANY_ADMIN")
        );
    }

    public void requireMembership(UUID organizationId, UUID userId) {
        getMembershipOrThrow(userId, organizationId);
    }

    public void requireOwnerOrAdmin(UUID organizationId, UUID userId) {
        Membership membership = getMembershipOrThrow(userId, organizationId);
        String userRole = membership.getRole();
        if (!"OWNER".equals(userRole) && !"ADMIN".equals(userRole) && !isGlobalAdmin(userRole)) {
            throw new AccessDeniedException("Insufficient permissions. Required role: OWNER or ADMIN");
        }
    }

    public void requireOwner(UUID organizationId, UUID userId) {
        Membership membership = getMembershipOrThrow(userId, organizationId);
        if (!"OWNER".equals(membership.getRole()) && !isGlobalAdmin(membership.getRole())) {
            throw new AccessDeniedException("Only organization owner can perform this action");
        }
    }

    @Transactional(readOnly = true)
    public List<MembershipResponse> findAllByOrganizationResponse(UUID organizationId, UUID authenticatedUserId) {
        // Verify membership
        requireMembership(organizationId, authenticatedUserId);

        List<Membership> memberships = membershipRepository.findAllByOrganizationId(organizationId);
        return memberships.stream()
                .map(this::toResponse)
                .toList();
    }

    // =========================
    // ENTITY TO DTO
    // =========================

    private MembershipResponse toResponse(Membership membership) {
        return new MembershipResponse(
                membership.getId(),
                membership.getUserId(),
                membership.getOrganization().getId(),
                membership.getRole(),
                membership.getStatus(),
                membership.getJoinedAt(),
                membership.getCreatedAt()
        );
    }

    public MembershipResponse createInitialOwner(
            UUID organizationId,
            UUID userId
    ) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
                );

        if (membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId)) {
            throw CustomResponseException.resourceAlreadyExists(
                    "User is already a member of this organization"
            );
        }

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membership.setJoinedAt(Instant.now());

        return toResponse(membershipRepository.save(membership));
    }
}