package com.axora.auth.service;

import com.axora.auth.entity.RefreshToken;
import com.axora.auth.entity.User;
import com.axora.auth.repository.RefreshTokenRepository;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    @Value("${app.jwt.refresh-token-expiration:604800}")
    private long refreshTokenExpiration;

    @Transactional
    public String createRefreshToken(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound("User not found")
                );

        byte[] randomBytes = new byte[64];
        SECURE_RANDOM.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setToken(hashToken(rawToken));
        refreshToken.setExpiresAt(
                Instant.now().plusSeconds(refreshTokenExpiration)
        );
        refreshToken.setRevoked(false);

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional(readOnly = true)
    public User validateRefreshToken(String rawToken) {

        String hashedToken = hashToken(rawToken);

        RefreshToken refreshToken = refreshTokenRepository
                .findByToken(hashedToken)
                .orElseThrow(() ->
                        CustomResponseException.badCredentials()
                );

        if (refreshToken.isRevoked()) {
            throw CustomResponseException.badCredentials();
        }

        if (refreshToken.getExpiresAt().isBefore(Instant.now())) {
            throw CustomResponseException.badCredentials();
        }

        if (!refreshToken.getUser().isEnabled()) {
            throw CustomResponseException.badCredentials();
        }

        return refreshToken.getUser();
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {

        String hashedToken = hashToken(rawToken);

        RefreshToken refreshToken = refreshTokenRepository
                .findByToken(hashedToken)
                .orElseThrow(() ->
                        CustomResponseException.badCredentials()
                );

        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);
    }

    @Transactional
    public void revokeAllUserTokens(UUID userId) {

        List<RefreshToken> tokens =
                refreshTokenRepository.findAllByUser_IdAndRevokedFalse(userId);

        tokens.forEach(token -> token.setRevoked(true));

        refreshTokenRepository.saveAll(tokens);
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            return Base64.getEncoder().encodeToString(hash);

        } catch (Exception exception) {
            throw new IllegalStateException("Could not hash refresh token");
        }
    }
}