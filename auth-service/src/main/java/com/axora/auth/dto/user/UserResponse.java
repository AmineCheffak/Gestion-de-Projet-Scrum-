package com.axora.auth.dto.user;

import com.axora.auth.entity.Role;
import com.axora.auth.entity.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(

        UUID id,
        String firstName,
        String lastName,
        String email,
        Role role,
        UserStatus status,
        Instant createdAt,
        Instant updatedAt

) {}