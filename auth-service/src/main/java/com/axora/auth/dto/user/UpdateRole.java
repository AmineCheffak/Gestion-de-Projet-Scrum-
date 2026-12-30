package com.axora.auth.dto.user;

import com.axora.auth.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRole(

        @NotNull(message = "Role is required")
        Role role

) {}
