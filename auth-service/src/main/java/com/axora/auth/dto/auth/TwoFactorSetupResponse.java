package com.axora.auth.dto.auth;

public record TwoFactorSetupResponse(
        String secret,
        String otpauthUrl
) {}