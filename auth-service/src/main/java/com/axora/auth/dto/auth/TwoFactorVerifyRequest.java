package com.axora.auth.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TwoFactorVerifyRequest(

        @NotBlank(message = "Challenge token is required")
        String challengeToken,

        @NotBlank(message = "Verification code is required")
        @Pattern(
                regexp = "^[0-9]{6}$",
                message = "Verification code must contain 6 digits"
        )
        String code

) {}