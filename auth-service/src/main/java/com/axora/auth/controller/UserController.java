package com.axora.auth.controller;

import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UpdateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.dto.user.UpdateRole;
import com.axora.auth.entity.Role;
import com.axora.auth.response.GlobalResponse;
import com.axora.auth.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // GET CURRENT AUTHENTICATED USER
    @GetMapping("/me")
    public ResponseEntity<GlobalResponse<UserResponse>> getCurrentUser(
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId(jwt);

        UserResponse user = userService.findUserById(authenticatedUserId);

        return ResponseEntity.ok(new GlobalResponse<>(user));
    }

    // GET ALL USERS
    @GetMapping({"", "/"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<GlobalResponse<List<UserResponse>>> findAll() {

        List<UserResponse> users = userService.findAllUsers();

        return ResponseEntity.ok(new GlobalResponse<>(users));
    }

    // CREATE USER
    @PostMapping
    public ResponseEntity<GlobalResponse<UserResponse>> createUser(
            @Valid @RequestBody CreateUserRequest request
    ) {

        UserResponse user = userService.createUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new GlobalResponse<>(user));
    }

    // UPDATE USER
    @PutMapping("/{id}")
    public ResponseEntity<GlobalResponse<UserResponse>> updateUser(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId(jwt);

        if (!id.equals(authenticatedUserId)) {
            throw new AccessDeniedException(
                    "You can only update your own profile"
            );
        }

        UserResponse updatedUser = userService.updateUser(id, request);

        return ResponseEntity.ok(new GlobalResponse<>(updatedUser));
    }

    // UPDATE USER ROLE
    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<GlobalResponse<UserResponse>> updateRole(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRole request,
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId(jwt);

        UserResponse updatedUser = userService.updateUserRole(
                id,
                request.role(),
                authenticatedUserId
        );

        return ResponseEntity.ok(new GlobalResponse<>(updatedUser));
    }

    // DELETE USER
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId(jwt);

        userService.deleteUser(id, authenticatedUserId);

        return ResponseEntity.noContent().build();
    }

    // GET USER BY ID
    @GetMapping("/{id}")
    public ResponseEntity<GlobalResponse<UserResponse>> findById(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId(jwt);

        String role = jwt.getClaimAsString("role");

        if (!id.equals(authenticatedUserId)
                && !Role.ADMIN.name().equals(role)) {

            throw new AccessDeniedException(
                    "You can only access your own profile"
            );
        }

        UserResponse user = userService.findUserById(id);

        return ResponseEntity.ok(new GlobalResponse<>(user));
    }

    // EXTRACT AUTHENTICATED USER ID
    private UUID getAuthenticatedUserId(Jwt jwt) {

        if (jwt == null || jwt.getSubject() == null) {
            throw new AccessDeniedException("Invalid authentication");
        }

        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException("Invalid authentication");
        }
    }
}