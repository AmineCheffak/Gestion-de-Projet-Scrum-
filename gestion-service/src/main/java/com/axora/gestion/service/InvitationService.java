package com.axora.gestion.service;

import com.axora.gestion.dto.invitation.InvitationResponse;
import com.axora.gestion.entity.Invitation;
import com.axora.gestion.entity.Membership;
import com.axora.gestion.entity.Organization;
import com.axora.gestion.repository.InvitationRepository;
import com.axora.gestion.repository.MembershipRepository;
import com.axora.gestion.repository.OrganizationRepository;
import com.axora.gestion.response.CustomResponseException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_LENGTH = 32; // 256 bits

    public InvitationResponse create(
            UUID organizationId,
            UUID invitedByUserId,
            String email,
            String role
    ) {

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Organization not found"
                        )
        );

        // Authorization: require OWNER or ADMIN in the organization
        requireOwnerOrAdmin(organizationId, invitedByUserId);

        if (invitationRepository.existsByOrganizationIdAndEmailAndStatus(
                organizationId, email, "PENDING")) {

            throw CustomResponseException.resourceAlreadyExists(
                    "A pending invitation already exists for this email"
            );
        }

        // Generate secure random token
        String token = generateSecureToken();
        String tokenHash = hashToken(token);

        Invitation invitation = new Invitation();

        invitation.setOrganization(organization);
        invitation.setInvitedByUserId(invitedByUserId);
        invitation.setEmail(email);
        invitation.setRole(role);
        invitation.setTokenHash(tokenHash);
        invitation.setStatus("PENDING");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400)); // 24 hours

        Invitation saved = invitationRepository.save(invitation);

        // Return response with plain token (not persisted)
        return toResponseWithToken(saved, token);
    }

    @Transactional(readOnly = true)
    public Invitation findById(UUID id) {

        return invitationRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Invitation not found"
                        )
                );
    }

    @Transactional(readOnly = true)
    public List<Invitation> findAllByOrganization(UUID organizationId) {

        return invitationRepository.findAllByOrganizationId(organizationId);
    }

    @Transactional(readOnly = true)
    public List<Invitation> findAllByEmail(String email) {

        return invitationRepository.findAllByEmailIgnoreCase(email);
    }

    /**
     * Accept an invitation using the token (not ID).
     * This is the public endpoint that invited users call.
     */
    public InvitationResponse acceptByToken(String token) {
        String tokenHash = hashToken(token);
        Invitation invitation = invitationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() ->
                        CustomResponseException.badRequest(
                                "Invalid invitation token"
                        )
                );

        if (!invitation.getStatus().equals("PENDING")) {
            throw CustomResponseException.badRequest(
                    "Invitation is not pending"
            );
        }

        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            throw CustomResponseException.badRequest(
                    "Invitation has expired"
            );
        }

        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(Instant.now());

        return toResponse(invitationRepository.save(invitation));
    }

    /**
     * Accept an invitation by ID (for internal/admin use).
     */
    public Invitation accept(UUID id) {

        Invitation invitation = findById(id);

        if (!invitation.getStatus().equals("PENDING")) {
            throw CustomResponseException.badRequest(
                    "Invitation is not pending"
            );
        }

        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            throw CustomResponseException.badRequest(
                    "Invitation has expired"
            );
        }

        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(Instant.now());

        return invitationRepository.save(invitation);
    }

    public InvitationResponse cancel(UUID id, UUID authenticatedUserId) {

        Invitation invitation = findById(id);

        // Authorization: require OWNER or ADMIN in the organization
        requireOwnerOrAdmin(invitation.getOrganization().getId(), authenticatedUserId);

        if (!invitation.getStatus().equals("PENDING")) {
            throw CustomResponseException.badRequest(
                    "Only pending invitations can be cancelled"
            );
        }

        invitation.setStatus("CANCELLED");

        return toResponse(invitationRepository.save(invitation));
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> findAllByOrganizationResponse(UUID organizationId, UUID authenticatedUserId) {
        // Verify membership
        requireMembership(organizationId, authenticatedUserId);

        List<Invitation> invitations = invitationRepository.findAllByOrganizationId(organizationId);
        return invitations.stream()
                .map(this::toResponse)
                .toList();
    }

    // =========================
    // AUTHORIZATION HELPERS
    // =========================

    private boolean isGlobalAdmin(String role) {
        return role != null && (
                role.equals("ADMIN") ||
                role.equals("COMPANY_ADMIN")
        );
    }

    public void requireMembership(UUID organizationId, UUID userId) {
        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> CustomResponseException.forbidden(
                        "You are not a member of this organization"
                ));
    }

    public void requireOwnerOrAdmin(UUID organizationId, UUID userId) {
        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> CustomResponseException.forbidden(
                        "You are not a member of this organization"
                ));
        String userRole = membership.getRole();
        if (!"OWNER".equals(userRole) && !"ADMIN".equals(userRole) && !isGlobalAdmin(userRole)) {
            throw new AccessDeniedException("Insufficient permissions. Required role: OWNER or ADMIN");
        }
    }

    // =========================
    // ENTITY TO DTO
    // =========================

    private InvitationResponse toResponse(Invitation invitation) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getOrganization().getId(),
                invitation.getInvitedByUserId(),
                invitation.getEmail(),
                invitation.getRole(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                invitation.getAcceptedAt(),
                invitation.getCreatedAt(),
                null
        );
    }

    private InvitationResponse toResponseWithToken(Invitation invitation, String token) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getOrganization().getId(),
                invitation.getInvitedByUserId(),
                invitation.getEmail(),
                invitation.getRole(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                invitation.getAcceptedAt(),
                invitation.getCreatedAt(),
                token
        );
    }

    /**
     * Generate a cryptographically secure random token.
     */
    private String generateSecureToken() {
        byte[] bytes = new byte[TOKEN_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Hash the token using SHA-256 for secure storage.
     */
    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}