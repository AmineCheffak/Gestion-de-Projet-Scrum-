package com.axora.gestion.service;

import com.axora.gestion.dto.invitation.InvitationResponse;
import com.axora.gestion.entity.Invitation;
import com.axora.gestion.entity.Membership;
import com.axora.gestion.entity.Organization;
import com.axora.gestion.repository.InvitationRepository;
import com.axora.gestion.repository.MembershipRepository;
import com.axora.gestion.repository.OrganizationRepository;
import com.axora.gestion.response.CustomResponseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private InvitationRepository invitationRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private InvitationService invitationService;

    // Helper to compute SHA-256 hash like the service does
    private String hashToken(String token) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    // =========================
    // CREATE INVITATION TESTS
    // =========================

    @Test
    @DisplayName("Should create a new invitation successfully")
    void shouldCreateInvitationSuccessfully() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID invitedByUserId = UUID.randomUUID();
        String email = "newuser@test.com";
        String role = "MEMBER";

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");

        Membership inviterMembership = new Membership();
        inviterMembership.setId(UUID.randomUUID());
        inviterMembership.setUserId(invitedByUserId);
        inviterMembership.setOrganization(organization);
        inviterMembership.setRole("OWNER");
        inviterMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(invitedByUserId, organizationId))
                .thenReturn(Optional.of(inviterMembership));
        when(invitationRepository.existsByOrganizationIdAndEmailAndStatus(organizationId, email, "PENDING"))
                .thenReturn(false);
        when(invitationRepository.save(any(Invitation.class)))
                .thenAnswer(invocation -> {
                    Invitation inv = invocation.getArgument(0);
                    // Simulate @PrePersist callback that sets createdAt
                    if (inv.getCreatedAt() == null) {
                        inv.setCreatedAt(Instant.now());
                    }
                    inv.setId(UUID.randomUUID());
                    return inv;
                });

        // Act
        InvitationResponse response = invitationService.create(organizationId, invitedByUserId, email, role);

        // Assert
        assertNotNull(response);
        assertEquals(email, response.email());
        assertEquals(organizationId, response.organizationId());
        assertEquals(role, response.role());
        assertEquals("PENDING", response.status());
        assertNotNull(response.token());
        assertNotNull(response.expiresAt());
        assertNotNull(response.createdAt());

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(invitedByUserId, organizationId);
        verify(invitationRepository).existsByOrganizationIdAndEmailAndStatus(organizationId, email, "PENDING");
        verify(invitationRepository).save(any(Invitation.class));
    }

    @Test
    @DisplayName("Should reject creating invitation when organization not found")
    void shouldRejectCreateWhenOrganizationNotFound() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID invitedByUserId = UUID.randomUUID();
        String email = "newuser@test.com";

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.create(organizationId, invitedByUserId, email, "MEMBER")
        );

        verify(organizationRepository).findById(organizationId);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    @Test
    @DisplayName("Should reject creating invitation when email already invited")
    void shouldRejectCreateWhenEmailAlreadyInvited() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID invitedByUserId = UUID.randomUUID();
        String email = "existing@test.com";

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership inviterMembership = new Membership();
        inviterMembership.setId(UUID.randomUUID());
        inviterMembership.setUserId(invitedByUserId);
        inviterMembership.setOrganization(organization);
        inviterMembership.setRole("OWNER");
        inviterMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(invitedByUserId, organizationId))
                .thenReturn(Optional.of(inviterMembership));
        when(invitationRepository.existsByOrganizationIdAndEmailAndStatus(organizationId, email, "PENDING"))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.create(organizationId, invitedByUserId, email, "MEMBER")
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(invitedByUserId, organizationId);
        verify(invitationRepository).existsByOrganizationIdAndEmailAndStatus(organizationId, email, "PENDING");
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    @Test
    @DisplayName("Should reject creating invitation when user lacks permissions")
    void shouldRejectCreateWhenUserLacksPermissions() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID invitedByUserId = UUID.randomUUID();
        String email = "newuser@test.com";

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership inviterMembership = new Membership();
        inviterMembership.setId(UUID.randomUUID());
        inviterMembership.setUserId(invitedByUserId);
        inviterMembership.setOrganization(organization);
        inviterMembership.setRole("MEMBER");
        inviterMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(invitedByUserId, organizationId))
                .thenReturn(Optional.of(inviterMembership));

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> invitationService.create(organizationId, invitedByUserId, email, "MEMBER")
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(invitedByUserId, organizationId);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    // =========================
    // FIND BY ID TESTS
    // =========================

    @Test
    @DisplayName("Should return invitation by ID")
    void shouldReturnInvitationById() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("test@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        // Act
        Invitation found = invitationService.findById(invitationId);

        // Assert
        assertNotNull(found);
        assertEquals(invitationId, found.getId());
        assertEquals("test@test.com", found.getEmail());

        verify(invitationRepository).findById(invitationId);
    }

    @Test
    @DisplayName("Should throw exception when invitation not found by ID")
    void shouldThrowExceptionWhenInvitationNotFoundById() {
        // Arrange
        UUID invitationId = UUID.randomUUID();

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.findById(invitationId)
        );

        verify(invitationRepository).findById(invitationId);
    }

    // =========================
    // FIND ALL BY ORGANIZATION TESTS
    // =========================

    @Test
    @DisplayName("Should return all invitations for an organization when user is member")
    void shouldReturnAllInvitationsByOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation1 = new Invitation();
        invitation1.setId(UUID.randomUUID());
        invitation1.setEmail("user1@test.com");
        invitation1.setOrganization(organization);
        invitation1.setRole("MEMBER");
        invitation1.setStatus("PENDING");
        invitation1.setTokenHash("token1");
        invitation1.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation1.setCreatedAt(Instant.now());

        Invitation invitation2 = new Invitation();
        invitation2.setId(UUID.randomUUID());
        invitation2.setEmail("user2@test.com");
        invitation2.setOrganization(organization);
        invitation2.setRole("ADMIN");
        invitation2.setStatus("PENDING");
        invitation2.setTokenHash("token2");
        invitation2.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation2.setCreatedAt(Instant.now());

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(invitationRepository.findAllByOrganizationId(organizationId))
                .thenReturn(List.of(invitation1, invitation2));

        // Act
        List<InvitationResponse> response = invitationService.findAllByOrganizationResponse(organizationId, authenticatedUserId);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals("user1@test.com", response.get(0).email());
        assertEquals("user2@test.com", response.get(1).email());
        // Token should not be included in list response
        assertNull(response.get(0).token());

        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(invitationRepository).findAllByOrganizationId(organizationId);
    }

    @Test
    @DisplayName("Should reject findAllByOrganizationResponse when user not member")
    void shouldRejectFindAllByOrganizationResponseWhenUserNotMember() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.findAllByOrganizationResponse(organizationId, authenticatedUserId)
        );

        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(invitationRepository, never()).findAllByOrganizationId(any(UUID.class));
    }

    // =========================
    // ACCEPT INVITATION BY TOKEN TESTS
    // =========================

    @Test
    @DisplayName("Should accept invitation successfully using token")
    void shouldAcceptInvitationSuccessfully() {
        // Arrange
        String token = "valid-token-123456789012345678901234"; // 32 chars minimum for SecureRandom
        String tokenHash = hashToken(token);
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash(tokenHash);
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        // Capture the saved invitation to verify status change
        ArgumentCaptor<Invitation> invitationCaptor = ArgumentCaptor.forClass(Invitation.class);

        when(invitationRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(invitation));
        when(invitationRepository.save(any(Invitation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act - acceptByToken takes only the token, no userId
        InvitationResponse response = invitationService.acceptByToken(token);

        // Assert
        assertNotNull(response);
        assertEquals("ACCEPTED", response.status());
        assertNotNull(response.acceptedAt());
        assertNull(response.token()); // Token not returned in accept response

        verify(invitationRepository).findByTokenHash(tokenHash);
        verify(invitationRepository).save(invitationCaptor.capture());

        // Verify the saved invitation has ACCEPTED status
        Invitation saved = invitationCaptor.getValue();
        assertEquals("ACCEPTED", saved.getStatus());
        assertNotNull(saved.getAcceptedAt());
    }

    @Test
    @DisplayName("Should reject accepting invitation when token not found")
    void shouldRejectAcceptWhenTokenNotFound() {
        // Arrange
        String token = "invalid-token-123456789012345678901234";
        String tokenHash = hashToken(token);

        when(invitationRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.acceptByToken(token)
        );

        verify(invitationRepository).findByTokenHash(tokenHash);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    @Test
    @DisplayName("Should reject accepting invitation when already used")
    void shouldRejectAcceptWhenAlreadyUsed() {
        // Arrange
        String token = "used-token-123456789012345678901234";
        String tokenHash = hashToken(token);
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("ACCEPTED");
        invitation.setTokenHash(tokenHash);
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        when(invitationRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(invitation));

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.acceptByToken(token)
        );

        verify(invitationRepository).findByTokenHash(tokenHash);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    @Test
    @DisplayName("Should reject accepting invitation when expired")
    void shouldRejectAcceptWhenExpired() {
        // Arrange
        String token = "expired-token-123456789012345678901234";
        String tokenHash = hashToken(token);
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash(tokenHash);
        invitation.setExpiresAt(Instant.now().minusSeconds(3600)); // Expired 1 hour ago
        invitation.setCreatedAt(Instant.now().minusSeconds(7200));

        when(invitationRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(invitation));

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.acceptByToken(token)
        );

        verify(invitationRepository).findByTokenHash(tokenHash);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }

    // =========================
    // CANCEL INVITATION TESTS
    // =========================


    @Test
    @DisplayName("Should reject cancel invitation when not found")
    void shouldRejectCancelWhenNotFound() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.cancel(invitationId, authenticatedUserId)
        );

        verify(invitationRepository).findById(invitationId);
        verify(invitationRepository, never()).save(any(Invitation.class));
    }



    // =========================
    // ACCEPT BY ID TESTS
    // =========================



    @Test
    @DisplayName("Should reject duplicate pending invitation")
    void shouldRejectDuplicatePendingInvitation() {
        UUID organizationId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership owner = new Membership();
        owner.setRole("OWNER");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(ownerId, organizationId))
                .thenReturn(Optional.of(owner));

        when(invitationRepository.existsByOrganizationIdAndEmailAndStatus(
                organizationId, "test@example.com", "PENDING"))
                .thenReturn(true);

        assertThrows(CustomResponseException.class, () ->
                invitationService.create(
                        organizationId,
                        ownerId,
                        "test@example.com",
                        "MEMBER"
                )
        );

        verify(invitationRepository, never()).save(any());
    }
    @Test
    @DisplayName("Should reject invalid invitation token")
    void shouldRejectInvalidToken() {

        when(invitationRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(CustomResponseException.class, () ->
                invitationService.acceptByToken("invalid-token")
        );

        verify(invitationRepository, never()).save(any());
    }
    @Test
    @DisplayName("Should reject expired invitation")
    void shouldRejectExpiredInvitation() {

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setStatus("PENDING");
        invitation.setExpiresAt(Instant.now().minusSeconds(3600));

        when(invitationRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(invitation));

        assertThrows(CustomResponseException.class, () ->
                invitationService.acceptByToken("expired-token")
        );

        verify(invitationRepository, never()).save(any());
    }
    @Test
    @DisplayName("Should cancel invitation successfully")
    void shouldCancelInvitationSuccessfully() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        Membership ownerMembership = new Membership();
        ownerMembership.setId(UUID.randomUUID());
        ownerMembership.setUserId(authenticatedUserId);
        ownerMembership.setOrganization(organization);
        ownerMembership.setRole("OWNER");
        ownerMembership.setStatus("ACTIVE");

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        when(membershipRepository.findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId))
                .thenReturn(Optional.of(ownerMembership));

        when(invitationRepository.save(any(Invitation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        InvitationResponse response =
                invitationService.cancel(invitationId, authenticatedUserId);

        // Assert
        assertNotNull(response);
        assertEquals(invitationId, response.id());
        assertEquals(organizationId, response.organizationId());
        assertEquals("newuser@test.com", response.email());
        assertEquals("CANCELLED", response.status());
        assertNull(response.token());

        // Verify
        verify(invitationRepository).findById(invitationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId);
        verify(invitationRepository).save(invitation);

        assertEquals("CANCELLED", invitation.getStatus());
    }
    @Test
    @DisplayName("Should reject cancel invitation when user lacks permissions")
    void shouldRejectCancelWhenUserLacksPermissions() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        Membership memberMembership = new Membership();
        memberMembership.setId(UUID.randomUUID());
        memberMembership.setUserId(authenticatedUserId);
        memberMembership.setOrganization(organization);
        memberMembership.setRole("MEMBER");
        memberMembership.setStatus("ACTIVE");

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        when(membershipRepository.findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId))
                .thenReturn(Optional.of(memberMembership));

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> invitationService.cancel(invitationId, authenticatedUserId)
        );

        // Verify
        verify(invitationRepository).findById(invitationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId);
        verify(invitationRepository, never()).save(any(Invitation.class));

        assertEquals("PENDING", invitation.getStatus());
    }
    @Test
    @DisplayName("Should reject cancel invitation when not pending")
    void shouldRejectCancelWhenNotPending() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("newuser@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("ACCEPTED");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        Membership ownerMembership = new Membership();
        ownerMembership.setId(UUID.randomUUID());
        ownerMembership.setUserId(authenticatedUserId);
        ownerMembership.setOrganization(organization);
        ownerMembership.setRole("OWNER");
        ownerMembership.setStatus("ACTIVE");

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        when(membershipRepository.findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId))
                .thenReturn(Optional.of(ownerMembership));

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.cancel(invitationId, authenticatedUserId)
        );

        // Verify
        verify(invitationRepository).findById(invitationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(
                authenticatedUserId, organizationId);
        verify(invitationRepository, never()).save(any(Invitation.class));

        assertEquals("ACCEPTED", invitation.getStatus());
    }
    @Test
    @DisplayName("Should accept invitation by ID successfully")
    void shouldAcceptInvitationByIdSuccessfully() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("member@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("PENDING");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        when(invitationRepository.save(any(Invitation.class)))
                .thenAnswer(invocationCall -> invocationCall.getArgument(0));

        // Act
        Invitation response = invitationService.accept(invitationId);

        // Assert
        assertNotNull(response);
        assertEquals(invitationId, response.getId());
        assertEquals("ACCEPTED", response.getStatus());
        assertNotNull(response.getAcceptedAt());

        verify(invitationRepository).findById(invitationId);
        verify(invitationRepository).save(invitation);
    }
    @Test
    @DisplayName("Should reject accepting invitation by ID when not pending")
    void shouldRejectAcceptByIdWhenNotPending() {
        // Arrange
        UUID invitationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setEmail("member@test.com");
        invitation.setOrganization(organization);
        invitation.setRole("MEMBER");
        invitation.setStatus("ACCEPTED");
        invitation.setTokenHash("test-token-hash");
        invitation.setExpiresAt(Instant.now().plusSeconds(86400));
        invitation.setCreatedAt(Instant.now());

        when(invitationRepository.findById(invitationId))
                .thenReturn(Optional.of(invitation));

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> invitationService.accept(invitationId)
        );

        // Verify
        verify(invitationRepository).findById(invitationId);
        verify(invitationRepository, never()).save(any(Invitation.class));

        assertEquals("ACCEPTED", invitation.getStatus());
    }
}