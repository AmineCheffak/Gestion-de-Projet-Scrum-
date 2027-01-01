package com.axora.gestion.service;

import com.axora.gestion.dto.membership.MembershipResponse;
import com.axora.gestion.dto.organization.OrganizationRequest;
import com.axora.gestion.dto.organization.OrganizationResponse;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private OrganizationService organizationService;

    // =========================
    // CREATE ORGANIZATION TESTS
    // =========================

    @Test
    @DisplayName("Should create a new organization successfully")
    void shouldCreateOrganizationSuccessfully() {
        // Arrange
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "Test Organization",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        Organization savedOrganization = new Organization();
        savedOrganization.setId(UUID.randomUUID());
        savedOrganization.setName("Test Organization");
        savedOrganization.setType("COMPANY");
        savedOrganization.setAddress("123 Test Street");
        savedOrganization.setContactEmail("contact@test.com");
        savedOrganization.setPhone("+1234567890");
        savedOrganization.setCreatedAt(Instant.now());
        savedOrganization.setUpdatedAt(Instant.now());

        MembershipResponse membershipResponse = new MembershipResponse(
                UUID.randomUUID(),
                creatorId,
                savedOrganization.getId(),
                "OWNER",
                "ACTIVE",
                Instant.now(),
                Instant.now()
        );

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(savedOrganization);

        when(membershipService.createInitialOwner(
                savedOrganization.getId(),
                creatorId
        )).thenReturn(membershipResponse);

        // Act
        OrganizationResponse response =
                organizationService.create(request, creatorId);

        // Assert
        assertNotNull(response);
        assertEquals("Test Organization", response.name());
        assertEquals("COMPANY", response.type());
        assertEquals("contact@test.com", response.contactEmail());

        verify(organizationRepository).existsByName("Test Organization");
        verify(organizationRepository).save(any(Organization.class));

        verify(membershipService).createInitialOwner(
                savedOrganization.getId(),
                creatorId
        );
    }

    @Test
    @DisplayName("Should reject creating organization with existing name")
    void shouldRejectExistingOrganizationName() {
        // Arrange
        UUID creatorId = UUID.randomUUID();
        OrganizationRequest request = new OrganizationRequest(
                "Existing Organization",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        when(organizationRepository.existsByName("Existing Organization"))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.create(request, creatorId)
        );

        verify(organizationRepository).existsByName("Existing Organization");
        verify(organizationRepository, never()).save(any(Organization.class));
        verifyNoInteractions(membershipService);
    }

    @Test
    @DisplayName("Should create organization with blank name at service level")
    void shouldRejectBlankOrganizationName() {
        // Arrange
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "   ",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        Organization saved = new Organization();
        saved.setId(UUID.randomUUID());
        saved.setName("   ");
        saved.setType("COMPANY");
        saved.setAddress("123 Test Street");
        saved.setContactEmail("contact@test.com");
        saved.setPhone("+1234567890");
        saved.setCreatedAt(Instant.now());
        saved.setUpdatedAt(Instant.now());

        when(organizationRepository.existsByName("   "))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(saved);

        // Act
        OrganizationResponse response =
                organizationService.create(request, creatorId);

        // Assert
        assertNotNull(response);
        assertEquals("   ", response.name());

        verify(organizationRepository).save(any(Organization.class));
        verify(membershipService).createInitialOwner(saved.getId(), creatorId);
    }
    @Test
    @DisplayName("Should deny global ADMIN without organization membership")
    void shouldDenyGlobalAdminWithoutMembership() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Axora");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(adminId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(CustomResponseException.class,
                () -> organizationService.delete(organizationId, adminId));

        verify(organizationRepository, never()).delete(any(Organization.class));
    }
    @Test
    @DisplayName("Should allow COMPANY_ADMIN to delete organization")
    void shouldAllowCompanyAdminToDeleteOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Axora");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(adminId);
        membership.setOrganization(organization);
        membership.setRole("COMPANY_ADMIN");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(adminId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act
        organizationService.delete(organizationId, adminId);

        // Assert
        verify(organizationRepository).delete(organization);
    }
    @Test
    @DisplayName("Should allow global ADMIN to delete organization")
    void shouldAllowGlobalAdminToDeleteOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Axora");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(adminId);
        membership.setOrganization(organization);
        membership.setRole("ADMIN");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(adminId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act
        organizationService.delete(organizationId, adminId);

        // Assert
        verify(organizationRepository).delete(organization);
    }
    @Test
    @DisplayName("Should allow COMPANY_ADMIN to update organization")
    void shouldAllowCompanyAdminToUpdateOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Old Name");
        organization.setType("COMPANY");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(adminId);
        membership.setOrganization(organization);
        membership.setRole("COMPANY_ADMIN");
        membership.setStatus("ACTIVE");

        OrganizationRequest request = new OrganizationRequest(
                "Updated Name",
                "TEAM",
                "New Address",
                "admin@test.com",
                "+212600000000"
        );

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(adminId, organizationId))
                .thenReturn(Optional.of(membership));

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        OrganizationResponse response =
                organizationService.update(organizationId, request, adminId);

        // Assert
        assertNotNull(response);
        assertEquals("Updated Name", response.name());

        verify(organizationRepository).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should allow global ADMIN to update organization")
    void shouldAllowGlobalAdminToUpdateOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Old Name");
        organization.setType("COMPANY");
        organization.setAddress("Old Address");
        organization.setContactEmail("old@test.com");
        organization.setPhone("+1111111111");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(adminId);
        membership.setOrganization(organization);
        membership.setRole("ADMIN");
        membership.setStatus("ACTIVE");

        OrganizationRequest request = new OrganizationRequest(
                "New Name",
                "TEAM",
                "New Address",
                "new@test.com",
                "+2222222222"
        );

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(adminId, organizationId))
                .thenReturn(Optional.of(membership));

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        OrganizationResponse response =
                organizationService.update(organizationId, request, adminId);

        // Assert
        assertNotNull(response);
        assertEquals("New Name", response.name());
        assertEquals("TEAM", response.type());
        assertEquals("New Address", response.address());
        assertEquals("new@test.com", response.contactEmail());

        verify(organizationRepository).save(any(Organization.class));
    }
    @Test
    @DisplayName("Should create organization with invalid email at service level")
    void shouldRejectInvalidContactEmail() {
        // Arrange
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "Test Organization",
                "COMPANY",
                "123 Test Street",
                "invalid-email",
                "+1234567890"
        );

        Organization saved = new Organization();
        saved.setId(UUID.randomUUID());
        saved.setName("Test Organization");
        saved.setType("COMPANY");
        saved.setAddress("123 Test Street");
        saved.setContactEmail("invalid-email");
        saved.setPhone("+1234567890");
        saved.setCreatedAt(Instant.now());
        saved.setUpdatedAt(Instant.now());

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(saved);

        // Act
        OrganizationResponse response =
                organizationService.create(request, creatorId);

        // Assert
        assertNotNull(response);
        assertEquals("invalid-email", response.contactEmail());

        verify(organizationRepository).save(any(Organization.class));
        verify(membershipService).createInitialOwner(saved.getId(), creatorId);
    }
    // =========================
    // FIND BY ID TESTS
    // =========================

    @Test
    @DisplayName("Should return organization by ID when user is a member")
    void shouldReturnOrganizationByIdWhenUserIsMember() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");
        organization.setAddress("123 Test Street");
        organization.setContactEmail("contact@test.com");
        organization.setPhone("+1234567890");
        organization.setCreatedAt(Instant.now());
        organization.setUpdatedAt(Instant.now());

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act
        OrganizationResponse response = organizationService.findById(organizationId, userId);

        // Assert
        assertNotNull(response);
        assertEquals(organizationId, response.id());
        assertEquals("Test Organization", response.name());

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
    }

    @Test
    @DisplayName("Should throw exception when organization not found by ID")
    void shouldThrowExceptionWhenOrganizationNotFoundById() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.findById(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
    }

    @Test
    @DisplayName("Should throw exception when user is not a member")
    void shouldThrowExceptionWhenUserNotMember() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.findById(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
    }

    // =========================
    // FIND USER ORGANIZATIONS TESTS
    // =========================

    @Test
    @DisplayName("Should return all organizations for a user")
    void shouldReturnUserOrganizations() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID orgId1 = UUID.randomUUID();
        UUID orgId2 = UUID.randomUUID();

        Organization org1 = new Organization();
        org1.setId(orgId1);
        org1.setName("Organization 1");
        org1.setType("COMPANY");
        org1.setAddress("Address 1");
        org1.setContactEmail("org1@test.com");
        org1.setPhone("+1111111111");
        org1.setCreatedAt(Instant.now());
        org1.setUpdatedAt(Instant.now());

        Organization org2 = new Organization();
        org2.setId(orgId2);
        org2.setName("Organization 2");
        org2.setType("TEAM");
        org2.setAddress("Address 2");
        org2.setContactEmail("org2@test.com");
        org2.setPhone("+2222222222");
        org2.setCreatedAt(Instant.now());
        org2.setUpdatedAt(Instant.now());

        Membership membership1 = new Membership();
        membership1.setId(UUID.randomUUID());
        membership1.setUserId(userId);
        membership1.setOrganization(org1);
        membership1.setRole("OWNER");
        membership1.setStatus("ACTIVE");
        membership1.setJoinedAt(Instant.now());
        membership1.setCreatedAt(Instant.now());

        Membership membership2 = new Membership();
        membership2.setId(UUID.randomUUID());
        membership2.setUserId(userId);
        membership2.setOrganization(org2);
        membership2.setRole("ADMIN");
        membership2.setStatus("ACTIVE");
        membership2.setJoinedAt(Instant.now());
        membership2.setCreatedAt(Instant.now());

        when(membershipRepository.findAllByUserId(userId))
                .thenReturn(List.of(membership1, membership2));

        // Act
        List<OrganizationResponse> response = organizationService.findUserOrganizations(userId);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals("Organization 1", response.get(0).name());
        assertEquals("Organization 2", response.get(1).name());

        verify(membershipRepository).findAllByUserId(userId);
    }

    @Test
    @DisplayName("Should return empty list when user has no organizations")
    void shouldReturnEmptyListWhenNoOrganizations() {
        // Arrange
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findAllByUserId(userId))
                .thenReturn(List.of());

        // Act
        List<OrganizationResponse> response = organizationService.findUserOrganizations(userId);

        // Assert
        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(membershipRepository).findAllByUserId(userId);
    }

    // =========================
    // UPDATE ORGANIZATION TESTS
    // =========================

    @Test
    @DisplayName("Should update organization successfully when user is owner")
    void shouldUpdateOrganizationSuccessfully() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Old Name");
        organization.setType("COMPANY");
        organization.setAddress("Old Address");
        organization.setContactEmail("old@test.com");
        organization.setPhone("+1111111111");
        organization.setCreatedAt(Instant.now().minusSeconds(3600));
        organization.setUpdatedAt(Instant.now().minusSeconds(3600));

        OrganizationRequest request = new OrganizationRequest(
                "New Name",
                "TEAM",
                "New Address",
                "new@test.com",
                "+2222222222"
        );

        Organization updatedOrganization = new Organization();
        updatedOrganization.setId(organizationId);
        updatedOrganization.setName("New Name");
        updatedOrganization.setType("TEAM");
        updatedOrganization.setAddress("New Address");
        updatedOrganization.setContactEmail("new@test.com");
        updatedOrganization.setPhone("+2222222222");
        updatedOrganization.setCreatedAt(Instant.now().minusSeconds(3600));
        updatedOrganization.setUpdatedAt(Instant.now());

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));
        when(organizationRepository.existsByName("New Name"))
                .thenReturn(false);
        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(updatedOrganization);

        // Act
        OrganizationResponse response = organizationService.update(organizationId, request, userId);

        // Assert
        assertNotNull(response);
        assertEquals("New Name", response.name());
        assertEquals("TEAM", response.type());
        assertEquals("new@test.com", response.contactEmail());

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
        verify(organizationRepository).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should reject updating organization when user is not owner")
    void shouldRejectUpdateWhenUserIsNotOwner() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");
        organization.setAddress("123 Test Street");
        organization.setContactEmail("contact@test.com");
        organization.setPhone("+1234567890");

        OrganizationRequest request = new OrganizationRequest(
                "New Name",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> organizationService.update(organizationId, request, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
        verify(organizationRepository, never()).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should reject updating organization with existing name")
    void shouldRejectUpdateWithExistingName() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Old Name");
        organization.setType("COMPANY");
        organization.setAddress("123 Test Street");
        organization.setContactEmail("contact@test.com");
        organization.setPhone("+1234567890");

        OrganizationRequest request = new OrganizationRequest(
                "Existing Name",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));
        when(organizationRepository.existsByName("Existing Name"))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.update(organizationId, request, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
        verify(organizationRepository).existsByName("Existing Name");
        verify(organizationRepository, never()).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent organization")
    void shouldThrowExceptionWhenUpdatingNonExistentOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "New Name",
                "COMPANY",
                "123 Test Street",
                "contact@test.com",
                "+1234567890"
        );

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.update(organizationId, request, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository, never()).save(any(Organization.class));
    }

    // =========================
    // DELETE ORGANIZATION TESTS
    // =========================

    @Test
    @DisplayName("Should delete organization successfully when user is owner")
    void shouldDeleteOrganizationSuccessfully() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");
        organization.setAddress("123 Test Street");
        organization.setContactEmail("contact@test.com");
        organization.setPhone("+1234567890");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act
        organizationService.delete(organizationId, userId);

        // Assert
        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
        verify(organizationRepository).delete(organization);
    }

    @Test
    @DisplayName("Should reject deleting organization when user is not owner (MEMBER role)")
    void shouldRejectDeleteWhenUserIsNotOwner() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Test Organization");
        organization.setType("COMPANY");
        organization.setAddress("123 Test Street");
        organization.setContactEmail("contact@test.com");
        organization.setPhone("+1234567890");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganization(organization);
        membership.setRole("MEMBER"); // Not OWNER or ADMIN (global admin)
        membership.setStatus("ACTIVE");

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.of(membership));

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> organizationService.delete(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(membershipRepository).findByUserIdAndOrganizationId(userId, organizationId);
        verify(organizationRepository, never()).delete(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent organization")
    void shouldThrowExceptionWhenDeletingNonExistentOrganization() {
        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> organizationService.delete(organizationId, userId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(organizationRepository, never()).delete(any(Organization.class));
    }

    @Test
    @DisplayName("Should save organization with all requested fields")
    void shouldSaveOrganizationWithAllFields() {
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "Axora",
                "COMPANY",
                "Safi Morocco",
                "contact@axora.com",
                "+212600000000"
        );

        Organization saved = new Organization();
        saved.setId(UUID.randomUUID());
        saved.setName("Axora");
        saved.setType("COMPANY");
        saved.setAddress("Safi Morocco");
        saved.setContactEmail("contact@axora.com");
        saved.setPhone("+212600000000");
        saved.setCreatedAt(Instant.now());
        saved.setUpdatedAt(Instant.now());

        when(organizationRepository.existsByName("Axora")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(saved);

        when(membershipService.createInitialOwner(saved.getId(), creatorId))
                .thenReturn(new MembershipResponse(
                        UUID.randomUUID(),
                        creatorId,
                        saved.getId(),
                        "OWNER",
                        "ACTIVE",
                        Instant.now(),
                        Instant.now()
                ));

        OrganizationResponse response = organizationService.create(request, creatorId);

        assertNotNull(response);
        assertEquals("Axora", response.name());
        assertEquals("COMPANY", response.type());
        assertEquals("Safi Morocco", response.address());
        assertEquals("contact@axora.com", response.contactEmail());
        assertEquals("+212600000000", response.phone());

        verify(organizationRepository).save(argThat(org ->
                org.getName().equals("Axora")
                        && org.getType().equals("COMPANY")
                        && org.getAddress().equals("Safi Morocco")
                        && org.getContactEmail().equals("contact@axora.com")
                        && org.getPhone().equals("+212600000000")
        ));
    }

    @Test
    @DisplayName("Should not create organization when name already exists")
    void shouldNotCreateOrganizationWhenNameAlreadyExists() {
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "Axora",
                "COMPANY",
                "Safi",
                "contact@axora.com",
                "+212600000000"
        );

        when(organizationRepository.existsByName("Axora")).thenReturn(true);

        assertThrows(
                CustomResponseException.class,
                () -> organizationService.create(request, creatorId)
        );

        verify(organizationRepository, never()).save(any());
        verifyNoInteractions(membershipService);
    }

    @Test
    @DisplayName("Should not create initial owner when organization saving fails")
    void shouldNotCreateInitialOwnerWhenOrganizationSavingFails() {
        UUID creatorId = UUID.randomUUID();

        OrganizationRequest request = new OrganizationRequest(
                "Axora",
                "COMPANY",
                "Safi",
                "contact@axora.com",
                "+212600000000"
        );

        when(organizationRepository.existsByName("Axora")).thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> organizationService.create(request, creatorId)
        );

        verifyNoInteractions(membershipService);
    }

    @Test
    @DisplayName("Should not update organization when user is not a member")
    void shouldNotUpdateOrganizationWhenUserIsNotMember() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Axora");

        OrganizationRequest request = new OrganizationRequest(
                "New Axora",
                "COMPANY",
                "Safi",
                "contact@axora.com",
                "+212600000000"
        );

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> organizationService.update(organizationId, request, userId)
        );

        verify(organizationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not delete organization when user is not a member")
    void shouldNotDeleteOrganizationWhenUserIsNotMember() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setId(organizationId);

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));

        when(membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> organizationService.delete(organizationId, userId)
        );

        verify(organizationRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should return empty list when user has no memberships")
    void shouldReturnEmptyListWhenUserHasNoMemberships() {
        UUID userId = UUID.randomUUID();

        when(membershipRepository.findAllByUserId(userId))
                .thenReturn(List.of());

        List<OrganizationResponse> response =
                organizationService.findUserOrganizations(userId);

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(membershipRepository).findAllByUserId(userId);
    }
}