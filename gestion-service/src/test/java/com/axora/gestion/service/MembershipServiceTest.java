package com.axora.gestion.service;

import com.axora.gestion.dto.membership.MembershipResponse;
import com.axora.gestion.entity.Membership;
import com.axora.gestion.entity.Organization;
import com.axora.gestion.repository.MembershipRepository;
import com.axora.gestion.repository.OrganizationRepository;
import com.axora.gestion.response.CustomResponseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private MembershipService membershipService;

    // =========================
    // CREATE MEMBERSHIP TESTS
    // =========================

    @Test
    @DisplayName("Should create a new membership successfully")
    void shouldCreateMembershipSuccessfully() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();
        String role = "ADMIN";

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(false);
        when(membershipRepository.save(any(Membership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act - service takes individual parameters, not a DTO
        MembershipResponse response = membershipService.create(organizationId, userId, role, authenticatedUserId);

        // Assert
        assertNotNull(response);
        assertEquals(userId, response.userId());
        assertEquals(organizationId, response.organizationId());
        assertEquals(role, response.role());
        assertEquals("ACTIVE", response.status());
        assertNotNull(response.joinedAt());

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).existsByUserIdAndOrganizationId(userId, organizationId);
        verify(membershipRepository).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should reject creating membership when organization not found")
    void shouldRejectCreateWhenOrganizationNotFound() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.create(organizationId, userId, "ADMIN", authenticatedUserId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should reject creating membership when user already member")
    void shouldRejectCreateWhenUserAlreadyMember() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.create(organizationId, userId, "ADMIN", authenticatedUserId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).existsByUserIdAndOrganizationId(userId, organizationId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should reject creating membership when authenticated user lacks permissions")
    void shouldRejectCreateWhenAuthenticatedUserLacksPermissions() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("MEMBER"); // Not OWNER or ADMIN
        authMembership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));

        // Act & Assert
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> membershipService.create(organizationId, userId, "ADMIN", authenticatedUserId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    // =========================
    // FIND BY ID TESTS
    // =========================

    @Test
    @DisplayName("Should return membership by ID")
    void shouldReturnMembershipById() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("ADMIN");
        membership.setStatus("ACTIVE");
        membership.setJoinedAt(Instant.now());
        membership.setCreatedAt(Instant.now());

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        // Act - service findById takes only id, not authenticatedUserId
        Membership found = membershipService.findById(membershipId);

        // Assert
        assertNotNull(found);
        assertEquals(membershipId, found.getId());
        assertEquals(userId, found.getUserId());

        verify(membershipRepository).findById(membershipId);
    }

    @Test
    @DisplayName("Should throw exception when membership not found by ID")
    void shouldThrowExceptionWhenMembershipNotFoundById() {
        // Arrange
        UUID membershipId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.findById(membershipId)
        );

        verify(membershipRepository).findById(membershipId);
    }

    // =========================
    // FIND ALL BY ORGANIZATION TESTS
    // =========================

    @Test
    @DisplayName("Should return all memberships for organization when user is member")
    void shouldReturnAllMembershipsForOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();
        UUID userId1 = UUID.randomUUID();
        UUID userId2 = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");

        Membership membership1 = new Membership();
        membership1.setId(UUID.randomUUID());
        membership1.setUserId(userId1);
        membership1.setOrganization(organization);
        membership1.setRole("ADMIN");
        membership1.setStatus("ACTIVE");
        membership1.setJoinedAt(Instant.now());
        membership1.setCreatedAt(Instant.now());

        Membership membership2 = new Membership();
        membership2.setId(UUID.randomUUID());
        membership2.setUserId(userId2);
        membership2.setOrganization(organization);
        membership2.setRole("MEMBER");
        membership2.setStatus("ACTIVE");
        membership2.setJoinedAt(Instant.now());
        membership2.setCreatedAt(Instant.now());

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(membershipRepository.findAllByOrganizationId(organizationId))
                .thenReturn(List.of(membership1, membership2));

        // Act - service uses findAllByOrganizationResponse
        List<MembershipResponse> response = membershipService.findAllByOrganizationResponse(organizationId, authenticatedUserId);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals("ADMIN", response.get(0).role());
        assertEquals("MEMBER", response.get(1).role());

        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).findAllByOrganizationId(organizationId);
    }

    @Test
    @DisplayName("Should throw exception when user not member of organization")
    void shouldThrowExceptionWhenUserNotMemberOfOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.findAllByOrganizationResponse(organizationId, authenticatedUserId)
        );

        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository, never()).findAllByOrganizationId(any(UUID.class));
    }

    // =========================
    // UPDATE ROLE TESTS
    // =========================

    @Test
    @DisplayName("Should update membership role successfully when user is owner or admin")
    void shouldUpdateMembershipRoleSuccessfully() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");
        membership.setJoinedAt(Instant.now().minusSeconds(3600));
        membership.setCreatedAt(Instant.now().minusSeconds(3600));

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(membershipRepository.save(any(Membership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act - service uses updateRole with individual parameters
        MembershipResponse response = membershipService.updateRole(membershipId, "ADMIN", authenticatedUserId);

        // Assert
        assertNotNull(response);
        assertEquals("ADMIN", response.role());

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should reject updating membership role when user is not owner or admin")
    void shouldRejectUpdateRoleWhenUserNotOwnerOrAdmin() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("MEMBER"); // Not OWNER or ADMIN
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));

        // Act & Assert
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> membershipService.updateRole(membershipId, "ADMIN", authenticatedUserId)
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent membership")
    void shouldThrowExceptionWhenUpdatingNonExistentMembership() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.updateRole(membershipId, "ADMIN", authenticatedUserId)
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    // =========================
    // UPDATE STATUS TESTS
    // =========================

    @Test
    @DisplayName("Should update membership status successfully")
    void shouldUpdateMembershipStatusSuccessfully() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));
        when(membershipRepository.save(any(Membership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Membership updated = membershipService.updateStatus(membershipId, "INACTIVE", authenticatedUserId);

        // Assert
        assertNotNull(updated);
        assertEquals("INACTIVE", updated.getStatus());

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).save(any(Membership.class));
    }

    // =========================
    // DELETE MEMBERSHIP TESTS
    // =========================

    @Test
    @DisplayName("Should delete membership successfully when user is owner")
    void shouldDeleteMembershipSuccessfully() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("OWNER");
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));

        // Act
        membershipService.delete(membershipId, authenticatedUserId);

        // Assert
        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository).delete(membership);
    }

    @Test
    @DisplayName("Should allow user to delete their own membership")
    void shouldAllowUserToDeleteOwnMembership() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(authenticatedUserId); // Same user deleting themselves
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        // No need for authMembership since user is deleting themselves
        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));

        // Act
        membershipService.delete(membershipId, authenticatedUserId);

        // Assert
        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository, never()).findByUserIdAndOrganizationId(any(), any());
        verify(membershipRepository).delete(membership);
    }

    @Test
    @DisplayName("Should reject deleting membership when user is not owner and not self")
    void shouldRejectDeleteWhenUserNotOwnerAndNotSelf() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership = new Membership();
        membership.setId(membershipId);
        membership.setUserId(userId); // Different user
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        Membership authMembership = new Membership();
        authMembership.setId(UUID.randomUUID());
        authMembership.setUserId(authenticatedUserId);
        authMembership.setOrganization(organization);
        authMembership.setRole("MEMBER"); // Regular member, not OWNER or ADMIN
        authMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(membership));
        when(membershipRepository.findByUserIdAndOrganizationId(authenticatedUserId, organizationId))
                .thenReturn(Optional.of(authMembership));

        // Act & Assert
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> membershipService.delete(membershipId, authenticatedUserId)
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository).findByUserIdAndOrganizationId(authenticatedUserId, organizationId);
        verify(membershipRepository, never()).delete(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent membership")
    void shouldThrowExceptionWhenDeletingNonExistentMembership() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.delete(membershipId, authenticatedUserId)
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository, never()).delete(any(Membership.class));
    }

    // =========================
    // FIND ALL BY USER TESTS
    // =========================

    @Test
    @DisplayName("Should return all memberships for a user")
    void shouldReturnAllMembershipsForUser() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID organizationId1 = UUID.randomUUID();
        UUID organizationId2 = UUID.randomUUID();

        Organization org1 = new Organization();
        org1.setId(organizationId1);

        Organization org2 = new Organization();
        org2.setId(organizationId2);

        Membership membership1 = new Membership();
        membership1.setId(UUID.randomUUID());
        membership1.setUserId(userId);
        membership1.setOrganization(org1);
        membership1.setRole("ADMIN");
        membership1.setStatus("ACTIVE");
        membership1.setJoinedAt(Instant.now());
        membership1.setCreatedAt(Instant.now());

        Membership membership2 = new Membership();
        membership2.setId(UUID.randomUUID());
        membership2.setUserId(userId);
        membership2.setOrganization(org2);
        membership2.setRole("MEMBER");
        membership2.setStatus("ACTIVE");
        membership2.setJoinedAt(Instant.now());
        membership2.setCreatedAt(Instant.now());

        when(membershipRepository.findAllByUserId(userId))
                .thenReturn(List.of(membership1, membership2));

        // Act
        List<Membership> response = membershipService.findAllByUser(userId);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.size());

        verify(membershipRepository).findAllByUserId(userId);
    }
    @Test
    @DisplayName("Should return all memberships by organization")
    void shouldReturnAllMembershipsByOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId1 = UUID.randomUUID();
        UUID userId2 = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership membership1 = new Membership();
        membership1.setId(UUID.randomUUID());
        membership1.setUserId(userId1);
        membership1.setOrganization(organization);
        membership1.setRole("OWNER");
        membership1.setStatus("ACTIVE");

        Membership membership2 = new Membership();
        membership2.setId(UUID.randomUUID());
        membership2.setUserId(userId2);
        membership2.setOrganization(organization);
        membership2.setRole("MEMBER");
        membership2.setStatus("ACTIVE");

        when(organizationRepository.existsById(organizationId))
                .thenReturn(true);

        when(membershipRepository.findAllByOrganizationId(organizationId))
                .thenReturn(List.of(membership1, membership2));

        // Act
        List<Membership> result =
                membershipService.findAllByOrganization(organizationId);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("OWNER", result.get(0).getRole());
        assertEquals("MEMBER", result.get(1).getRole());

        verify(organizationRepository).existsById(organizationId);
        verify(membershipRepository).findAllByOrganizationId(organizationId);
    }
    @Test
    @DisplayName("Should throw exception when organization does not exist")
    void shouldThrowExceptionWhenOrganizationNotFound() {
        // Arrange
        UUID organizationId = UUID.randomUUID();

        when(organizationRepository.existsById(organizationId))
                .thenReturn(false);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.findAllByOrganization(organizationId)
        );

        verify(organizationRepository).existsById(organizationId);
        verify(membershipRepository, never())
                .findAllByOrganizationId(any(UUID.class));
    }
    @Test
    @DisplayName("Should return empty list when user has no memberships")
    void shouldReturnEmptyListWhenUserHasNoMemberships() {
        // Arrange
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findAllByUserId(userId))
                .thenReturn(List.of());

        // Act
        List<Membership> result = membershipService.findAllByUser(userId);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(membershipRepository).findAllByUserId(userId);
    }
    @Test
    @DisplayName("Should deny updating membership status when user is not owner or admin")
    void shouldDenyUpdatingMembershipStatusWhenUserIsNotOwnerOrAdmin() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        Membership targetMembership = new Membership();
        targetMembership.setId(membershipId);
        targetMembership.setUserId(UUID.randomUUID());
        targetMembership.setOrganization(organization);
        targetMembership.setRole("MEMBER");
        targetMembership.setStatus("ACTIVE");

        Membership authenticatedMembership = new Membership();
        authenticatedMembership.setUserId(authenticatedUserId);
        authenticatedMembership.setOrganization(organization);
        authenticatedMembership.setRole("MEMBER");
        authenticatedMembership.setStatus("ACTIVE");

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.of(targetMembership));

        when(membershipRepository.findByUserIdAndOrganizationId(
                authenticatedUserId,
                organizationId
        )).thenReturn(Optional.of(authenticatedMembership));

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> membershipService.updateStatus(
                        membershipId,
                        "INACTIVE",
                        authenticatedUserId
                )
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when membership does not exist during status update")
    void shouldThrowExceptionWhenMembershipNotFoundDuringStatusUpdate() {
        // Arrange
        UUID membershipId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();

        when(membershipRepository.findById(membershipId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.updateStatus(
                        membershipId,
                        "INACTIVE",
                        authenticatedUserId
                )
        );

        verify(membershipRepository).findById(membershipId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }
    @Test
    @DisplayName("Should create initial owner successfully")
    void shouldCreateInitialOwnerSuccessfully() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(false);

        when(membershipRepository.save(any(Membership.class)))
                .thenAnswer(invocation -> {
                    Membership membership = invocation.getArgument(0);
                    membership.setId(UUID.randomUUID());
                    return membership;
                });

        // Act
        MembershipResponse result =
                membershipService.createInitialOwner(organizationId, userId);

        // Assert
        assertNotNull(result);
        assertNotNull(result.id());
        assertEquals(userId, result.userId());
        assertEquals(organizationId, result.organizationId());
        assertEquals("OWNER", result.role());
        assertEquals("ACTIVE", result.status());
        assertNotNull(result.joinedAt());

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository)
                .existsByUserIdAndOrganizationId(userId, organizationId);
        verify(membershipRepository).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when organization not found during initial owner creation")
    void shouldThrowExceptionWhenOrganizationNotFoundDuringInitialOwnerCreation() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.createInitialOwner(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository, never())
                .existsByUserIdAndOrganizationId(any(UUID.class), any(UUID.class));
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when user is already a member during initial owner creation")
    void shouldThrowExceptionWhenUserIsAlreadyMemberDuringInitialOwnerCreation() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.existsByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.createInitialOwner(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository)
                .existsByUserIdAndOrganizationId(userId, organizationId);
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    @DisplayName("Should throw exception when membership does not exist")
    void shouldThrowExceptionWhenMembershipDoesNotExist() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> membershipService.requireMembership(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
    @Test
    @DisplayName("Should return successfully when membership exists")
    void shouldReturnSuccessfullyWhenMembershipExists() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("OWNER");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act
        assertDoesNotThrow(() ->
                membershipService.requireMembership(organizationId, userId)
        );

        // Assert
        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }

    @Test
    @DisplayName("Should deny MEMBER when owner or admin is required")
    void shouldDenyMemberWhenOwnerOrAdminIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("MEMBER");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertThrows(AccessDeniedException.class, () ->
                membershipService.requireOwnerOrAdmin(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
    @Test
    @DisplayName("Should allow OWNER when owner or admin is required")
    void shouldAllowOwnerWhenOwnerOrAdminIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("OWNER");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertDoesNotThrow(() ->
                membershipService.requireOwnerOrAdmin(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }

    @Test
    @DisplayName("Should allow ADMIN when owner or admin is required")
    void shouldAllowAdminWhenOwnerOrAdminIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("ADMIN");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertDoesNotThrow(() ->
                membershipService.requireOwnerOrAdmin(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
    @Test
    @DisplayName("Should allow OWNER when owner is required")
    void shouldAllowOwnerWhenOwnerIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("OWNER");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertDoesNotThrow(() ->
                membershipService.requireOwner(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }

    @Test
    @DisplayName("Should deny MEMBER when owner is required")
    void shouldDenyMemberWhenOwnerIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("MEMBER");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertThrows(AccessDeniedException.class, () ->
                membershipService.requireOwner(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
    @Test
    @DisplayName("Should allow ADMIN when owner is required")
    void shouldAllowAdminWhenOwnerIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("ADMIN");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertDoesNotThrow(() ->
                membershipService.requireOwner(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }

    @Test
    @DisplayName("Should allow COMPANY_ADMIN when owner is required")
    void shouldAllowCompanyAdminWhenOwnerIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Membership membership = new Membership();
        membership.setUserId(userId);
        membership.setRole("COMPANY_ADMIN");

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertDoesNotThrow(() ->
                membershipService.requireOwner(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
    @Test
    @DisplayName("Should deny access when membership does not exist and owner is required")
    void shouldDenyWhenMembershipDoesNotExistAndOwnerIsRequired() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(CustomResponseException.class, () ->
                membershipService.requireOwner(organizationId, userId)
        );

        verify(membershipRepository)
                .findByUserIdAndOrganizationId(userId, organizationId);
    }
}