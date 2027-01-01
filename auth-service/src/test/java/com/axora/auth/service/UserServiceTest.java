package com.axora.auth.service;

import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UpdateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.entity.Role;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserStatus;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.axora.auth.service.UserEventPublisher;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserEventPublisher userEventPublisher;

    @InjectMocks
    private UserService userService;

    // =========================
    // UPDATE USER ROLE TESTS
    // =========================

    @Test
    @DisplayName("Should forbid admin from changing their own role")
    void shouldForbidAdminFromChangingOwnRole() {

        // Arrange
        UUID adminId = UUID.randomUUID();

        // Act & Assert
        assertThrows(
                AccessDeniedException.class,
                () -> userService.updateUserRole(
                        adminId,
                        Role.USER,
                        adminId
                )
        );

        // Repository must never be accessed
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should allow admin to change another user's role")
    void shouldAllowAdminToChangeAnotherUserRole() {

        // Arrange
        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        User targetUser = new User();
        targetUser.setId(targetUserId);
        targetUser.setFirstName("John");
        targetUser.setLastName("Doe");
        targetUser.setEmail("john@example.com");
        targetUser.setRole(Role.USER);

        when(userRepository.findById(targetUserId))
                .thenReturn(java.util.Optional.of(targetUser));

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        UserResponse response = userService.updateUserRole(
                targetUserId,
                Role.ADMIN,
                adminId
        );

        // Assert
        assertNotNull(response);
        assertEquals(Role.ADMIN, response.role());
        assertEquals(Role.ADMIN, targetUser.getRole());

        verify(userRepository).findById(targetUserId);
        verify(userRepository).save(targetUser);
    }

    @Test
    @DisplayName("Should reject null role")
    void shouldRejectNullRole() {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        assertThrows(
                CustomResponseException.class,
                () -> userService.updateUserRole(
                        targetUserId,
                        null,
                        adminId
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should throw exception when user does not exist")
    void shouldThrowExceptionWhenUserDoesNotExist() {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        when(userRepository.findById(targetUserId))
                .thenReturn(java.util.Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> userService.updateUserRole(
                        targetUserId,
                        Role.ADMIN,
                        adminId
                )
        );

        verify(userRepository).findById(targetUserId);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should forbid admin from deleting their own account")
    void shouldForbidAdminFromDeletingOwnAccount() {

        UUID adminId = UUID.randomUUID();

        assertThrows(
                AccessDeniedException.class,
                () -> userService.deleteUser(adminId, adminId)
        );

        verifyNoInteractions(userRepository);
    }


    @Test
    @DisplayName("Should allow admin to delete another user")
    void shouldAllowAdminToDeleteAnotherUser() {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        User targetUser = new User();
        targetUser.setId(targetUserId);

        when(userRepository.findById(targetUserId))
                .thenReturn(java.util.Optional.of(targetUser));

        userService.deleteUser(targetUserId, adminId);

        verify(userRepository).findById(targetUserId);
        verify(userRepository).delete(targetUser);
    }


    @Test
    @DisplayName("Should throw exception when deleting a non-existing user")
    void shouldThrowExceptionWhenDeletingNonExistingUser() {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        when(userRepository.findById(targetUserId))
                .thenReturn(java.util.Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> userService.deleteUser(targetUserId, adminId)
        );

        verify(userRepository).findById(targetUserId);
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    @DisplayName("Should create a new user successfully")
    void shouldCreateUserSuccessfully() {

        CreateUserRequest request = new CreateUserRequest(
                "John",
                "Doe",
                "JOHN@EXAMPLE.COM",
                "Password123!"
        );

        User savedUser = new User();
        savedUser.setId(UUID.randomUUID());
        savedUser.setFirstName("John");
        savedUser.setLastName("Doe");
        savedUser.setEmail("john@example.com");
        savedUser.setRole(Role.USER);
        savedUser.setStatus(UserStatus.ACTIVE);

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("Password123!"))
                .thenReturn("encoded-password");

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        UserResponse response = userService.createUser(request);

        assertNotNull(response);
        assertEquals("john@example.com", response.email());
        assertEquals(Role.USER, response.role());
        assertEquals(UserStatus.ACTIVE, response.status());

        verify(userRepository).existsByEmail("john@example.com");
        verify(passwordEncoder).encode("Password123!");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject creating a user with an existing email")
    void shouldRejectExistingEmail() {

        CreateUserRequest request = new CreateUserRequest(
                "John",
                "Doe",
                "john@example.com",
                "Password123!"
        );

        when(userRepository.existsByEmail("john@example.com"))
                .thenReturn(true);

        assertThrows(
                CustomResponseException.class,
                () -> userService.createUser(request)
        );

        verify(userRepository).existsByEmail("john@example.com");
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }


    @Test
    @DisplayName("Should reject blank email")
    void shouldRejectBlankEmail() {

        CreateUserRequest request = new CreateUserRequest(
                "John",
                "Doe",
                "   ",
                "Password123!"
        );

        assertThrows(
                CustomResponseException.class,
                () -> userService.createUser(request)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Should return all users")
    void shouldReturnAllUsers() {

        User user1 = new User();
        user1.setId(UUID.randomUUID());
        user1.setFirstName("John");
        user1.setLastName("Doe");
        user1.setEmail("john@example.com");
        user1.setRole(Role.USER);
        user1.setStatus(UserStatus.ACTIVE);

        User user2 = new User();
        user2.setId(UUID.randomUUID());
        user2.setFirstName("Jane");
        user2.setLastName("Smith");
        user2.setEmail("jane@example.com");
        user2.setRole(Role.ADMIN);
        user2.setStatus(UserStatus.ACTIVE);

        when(userRepository.findAll())
                .thenReturn(List.of(user1, user2));

        List<UserResponse> response = userService.findAllUsers();

        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals("john@example.com", response.get(0).email());
        assertEquals("jane@example.com", response.get(1).email());

        verify(userRepository).findAll();
    }

    @Test
    @DisplayName("Should return user by ID")
    void shouldReturnUserById() {

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setFirstName("John");
        user.setLastName("Doe");
        user.setEmail("john@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId))
                .thenReturn(java.util.Optional.of(user));

        UserResponse response = userService.findUserById(userId);

        assertNotNull(response);
        assertEquals(userId, response.id());
        assertEquals("John", response.firstName());
        assertEquals("Doe", response.lastName());
        assertEquals("john@example.com", response.email());

        verify(userRepository).findById(userId);
    }

    @Test
    @DisplayName("Should throw exception when user is not found by ID")
    void shouldThrowExceptionWhenUserIsNotFoundById() {

        UUID userId = UUID.randomUUID();

        when(userRepository.findById(userId))
                .thenReturn(java.util.Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> userService.findUserById(userId)
        );

        verify(userRepository).findById(userId);
    }

    @Test
    @DisplayName("Should update user successfully")
    void shouldUpdateUserSuccessfully() {

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setFirstName("John");
        user.setLastName("Doe");
        user.setEmail("john@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);

        UpdateUserRequest request = new UpdateUserRequest(
                "Jane",
                "Smith",
                "JANE@EXAMPLE.COM"
        );

        when(userRepository.findById(userId))
                .thenReturn(java.util.Optional.of(user));

        when(userRepository.existsByEmailAndIdNot("jane@example.com", userId))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.updateUser(userId, request);

        assertNotNull(response);
        assertEquals("Jane", response.firstName());
        assertEquals("Smith", response.lastName());
        assertEquals("jane@example.com", response.email());

        verify(userRepository).findById(userId);
        verify(userRepository).existsByEmailAndIdNot("jane@example.com", userId);
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should reject updating user with an existing email")
    void shouldRejectUpdatingUserWithExistingEmail() {

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setFirstName("John");
        user.setLastName("Doe");
        user.setEmail("john@example.com");

        UpdateUserRequest request = new UpdateUserRequest(
                "Jane",
                "Smith",
                "existing@example.com"
        );

        when(userRepository.findById(userId))
                .thenReturn(java.util.Optional.of(user));

        when(userRepository.existsByEmailAndIdNot("existing@example.com", userId))
                .thenReturn(true);

        assertThrows(
                CustomResponseException.class,
                () -> userService.updateUser(userId, request)
        );

        verify(userRepository).findById(userId);
        verify(userRepository).existsByEmailAndIdNot("existing@example.com", userId);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when updating a non-existing user")
    void shouldThrowExceptionWhenUpdatingNonExistingUser() {

        UUID userId = UUID.randomUUID();

        UpdateUserRequest request = new UpdateUserRequest(
                "Jane",
                "Smith",
                "jane@example.com"
        );

        when(userRepository.findById(userId))
                .thenReturn(java.util.Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> userService.updateUser(userId, request)
        );

        verify(userRepository).findById(userId);
        verify(userRepository, never())
                .existsByEmailAndIdNot(anyString(), any(UUID.class));
        verify(userRepository, never()).save(any(User.class));
    }


}