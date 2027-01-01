package com.axora.gestion.service;

import com.axora.gestion.dto.organization.OrganizationRequest;
import com.axora.gestion.dto.organization.OrganizationResponse;
import com.axora.gestion.entity.Membership;
import com.axora.gestion.entity.Organization;
import com.axora.gestion.repository.MembershipRepository;
import com.axora.gestion.repository.OrganizationRepository;
import com.axora.gestion.response.CustomResponseException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final MembershipService membershipService;

    public OrganizationResponse create(OrganizationRequest request, UUID creatorId) {

        if (organizationRepository.existsByName(request.name())) {
            throw CustomResponseException.resourceAlreadyExists(
                    "Organization already exists"
            );
        }

        // 1. Create organization entity from request
        Organization organization = new Organization();
        organization.setName(request.name());
        organization.setType(request.type());
        organization.setAddress(request.address());
        organization.setContactEmail(request.contactEmail());
        organization.setPhone(request.phone());

        // 2. Save organization
        Organization saved = organizationRepository.save(organization);

        // 3. Automatically add creator as the initial OWNER
        membershipService.createInitialOwner(
                saved.getId(),
                creatorId
        );

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse findById(UUID id, UUID authenticatedUserId) {

        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
                );

        // Authorization: require membership
        requireMembership(organization.getId(), authenticatedUserId);

        return toResponse(organization);
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> findUserOrganizations(UUID userId) {
        List<Membership> memberships = membershipRepository.findAllByUserId(userId);
        return memberships.stream()
                .map(m -> toResponse(m.getOrganization()))
                .toList();
    }

    public OrganizationResponse update(UUID id, OrganizationRequest request, UUID authenticatedUserId) {

        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
                );

        // Authorization: require OWNER role
        requireOwner(organization.getId(), authenticatedUserId);

        if (!organization.getName().equals(request.name())
                && organizationRepository.existsByName(request.name())) {
            throw CustomResponseException.resourceAlreadyExists(
                    "Organization name already exists"
            );
        }

        organization.setName(request.name());
        organization.setType(request.type());
        organization.setAddress(request.address());
        organization.setContactEmail(request.contactEmail());
        organization.setPhone(request.phone());

        return toResponse(organizationRepository.save(organization));
    }

    public void delete(UUID id, UUID authenticatedUserId) {

        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
                );

        // Authorization: require OWNER role
        requireOwner(organization.getId(), authenticatedUserId);

        organizationRepository.delete(organization);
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

    public void requireOwner(UUID organizationId, UUID userId) {
        Membership membership = getMembershipOrThrow(userId, organizationId);
        if (!"OWNER".equals(membership.getRole()) && !isGlobalAdmin(membership.getRole())) {
            throw new AccessDeniedException("Only organization owner can perform this action");
        }
    }

    // =========================
    // ENTITY TO DTO
    // =========================

    private OrganizationResponse toResponse(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getType(),
                organization.getAddress(),
                organization.getContactEmail(),
                organization.getPhone(),
                organization.getCreatedAt(),
                organization.getUpdatedAt()
        );
    }
}