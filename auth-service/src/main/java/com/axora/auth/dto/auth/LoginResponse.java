package com.axora.auth.dto.auth;

public record LoginResponse(
        boolean requiresTwoFactor,
        String challengeToken,
        String accessToken,
        String refreshToken,
        String tokenType,
        Long expiresIn,
        Long refreshExpiresIn
) {

    public static LoginResponse challenge(String challengeToken) {
        return new LoginResponse(
                true,
                challengeToken,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static LoginResponse authenticated(AuthTokenResponse token) {
        return new LoginResponse(
                false,
                null,
                token.accessToken(),
                token.refreshToken(),
                token.tokenType(),
                token.expiresIn(),
                token.refreshExpiresIn()
        );
    }
}