package com.axora.gestion.dto.membership;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MembershipRequest(

        @NotNull(message = "User ID is required")
        UUID userId,

        @NotBlank(message = "Role is required")
        String role

) {
}