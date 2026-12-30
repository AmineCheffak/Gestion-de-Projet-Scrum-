package com.axora.auth.service;

import com.axora.auth.dto.auth.TwoFactorSetupResponse;
import com.axora.auth.entity.User;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;

import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.secret.SecretGenerator;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TwoFactorService {

    private final UserRepository userRepository;
    private final SecretGenerator secretGenerator;
    private final CodeVerifier codeVerifier;

    @Transactional
    public TwoFactorSetupResponse setup(UUID userId) {

        User user = getUser(userId);

        if (user.isTwoFactorEnabled()) {
            throw CustomResponseException.badRequest(
                    "Two-factor authentication is already enabled"
            );
        }

        String secret = secretGenerator.generate();

        user.setTwoFactorSecret(secret);
        userRepository.save(user);

        String otpauthUrl = String.format(
                "otpauth://totp/AXORA:%s?secret=%s&issuer=AXORA&algorithm=SHA1&digits=6&period=30",
                user.getEmail(),
                secret
        );

        return new TwoFactorSetupResponse(secret, otpauthUrl);
    }

    @Transactional
    public void enable(UUID userId, String code) {

        User user = getUser(userId);

        if (user.isTwoFactorEnabled()) {
            throw CustomResponseException.badRequest(
                    "Two-factor authentication is already enabled"
            );
        }

        String secret = user.getTwoFactorSecret();

        if (secret == null || secret.isBlank()) {
            throw CustomResponseException.badRequest(
                    "Please setup two-factor authentication first"
            );
        }

        if (!codeVerifier.isValidCode(secret, code)) {
            throw CustomResponseException.badRequest(
                    "Invalid verification code"
            );
        }

        user.setTwoFactorEnabled(true);
        userRepository.save(user);
    }

    @Transactional
    public void disable(UUID userId, String code) {

        User user = getUser(userId);

        if (!user.isTwoFactorEnabled()) {
            throw CustomResponseException.badRequest(
                    "Two-factor authentication is not enabled"
            );
        }

        if (!codeVerifier.isValidCode(user.getTwoFactorSecret(), code)) {
            throw CustomResponseException.badRequest(
                    "Invalid verification code"
            );
        }

        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);

        userRepository.save(user);
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound("User not found")
                );
    }
}