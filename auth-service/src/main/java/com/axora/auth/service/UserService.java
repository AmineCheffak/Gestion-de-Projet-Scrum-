package com.axora.auth.service;

import lombok.extern.slf4j.Slf4j;
import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UpdateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.entity.Role;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserStatus;
import com.axora.auth.event.UserRegisteredEvent;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserEventPublisher userEventPublisher;

    // =========================
    // CREATE USER
    // =========================

    public UserResponse createUser(CreateUserRequest request) {

        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmail(email)) {
            throw CustomResponseException.resourceAlreadyExists(
                    "Email is already registered"
            );
        }

        User user = new User();

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);

        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);

        User savedUser = userRepository.save(user);

        // Publish UserRegisteredEvent
        UserRegisteredEvent event = new UserRegisteredEvent(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFirstName(),
                savedUser.getLastName(),
                savedUser.getCreatedAt()
        );

        log.info("Preparing to publish UserRegisteredEvent for user: {}",
                savedUser.getId());

        userEventPublisher.publishUserRegistered(event);

        log.info("UserRegisteredEvent publishing method completed");
        return toResponse(savedUser);
    }

    // =========================
    // FIND ALL USERS
    // =========================

    @Transactional(readOnly = true)
    public List<UserResponse> findAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // =========================
    // FIND USER BY ID
    // =========================

    @Transactional(readOnly = true)
    public UserResponse findUserById(UUID id) {

        User user = getUserOrThrow(id);

        return toResponse(user);
    }

    // =========================
    // UPDATE USER
    // =========================

    public UserResponse updateUser(
            UUID id,
            UpdateUserRequest request
    ) {

        User user = getUserOrThrow(id);

        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw CustomResponseException.resourceAlreadyExists(
                    "Email is already used by another user"
            );
        }

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);

        User updatedUser = userRepository.save(user);

        return toResponse(updatedUser);
    }

    // =========================
    // UPDATE USER ROLE
    // =========================

    public UserResponse updateUserRole(
            UUID id,
            Role role,
            UUID authenticatedAdminId
    ) {

        if (id.equals(authenticatedAdminId)) {
            throw new AccessDeniedException(
                    "You cannot change your own role"
            );
        }

        if (role == null) {
            throw CustomResponseException.badRequest(
                    "Role cannot be null"
            );
        }

        User user = getUserOrThrow(id);

        user.setRole(role);

        User updatedUser = userRepository.save(user);

        return toResponse(updatedUser);
    }

    // =========================
    // DELETE USER
    // =========================

    public void deleteUser(
            UUID id,
            UUID authenticatedAdminId
    ) {

        if (id.equals(authenticatedAdminId)) {
            throw new AccessDeniedException(
                    "You cannot delete your own account"
            );
        }

        User user = getUserOrThrow(id);

        userRepository.delete(user);
    }

    // =========================
    // FIND USER OR THROW
    // =========================

    private User getUserOrThrow(UUID id) {

        return userRepository.findById(id)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "User with id: " + id + " not found"
                        )
                );
    }

    // =========================
    // NORMALIZE EMAIL
    // =========================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw CustomResponseException.badRequest(
                    "Email is required"
            );
        }

        return email.trim().toLowerCase();
    }

    // =========================
    // ENTITY TO DTO
    // =========================

    private UserResponse toResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}