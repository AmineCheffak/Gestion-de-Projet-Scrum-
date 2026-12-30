package com.axora.auth.service;

import com.axora.auth.dto.auth.AuthTokenResponse;
import com.axora.auth.dto.auth.LoginRequest;
import com.axora.auth.dto.auth.LoginResponse;
import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.entity.Role;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserStatus;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;

import dev.samstevens.totp.code.CodeVerifier;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final RefreshTokenService refreshTokenService;
    private final CodeVerifier codeVerifier;
    private static final String JWT_ISSUER = "axora-auth";
    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String CHALLENGE_TOKEN_TYPE = "challenge";
    private static final String TWO_FACTOR_PURPOSE = "2fa_challenge";
    private static final long ACCESS_TOKEN_EXPIRATION = 900;
    private static final long CHALLENGE_TOKEN_EXPIRATION = 300;
    @Value("${app.jwt.refresh-token-expiration:604800}")
    private long refreshTokenExpiration;


    // =========================
    // REGISTER
    // =========================

    public UserResponse register(CreateUserRequest request) {

        String email = request.email().trim().toLowerCase();

        if (email.isBlank()) {
            throw CustomResponseException.badRequest("Email cannot be blank");
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw CustomResponseException.badRequest("Invalid email format");
        }
        if (request.password() == null
                || request.password().length() < 8
                || request.password().length() > 100) {
            throw CustomResponseException.badRequest(
                    "Password must contain between 8 and 100 characters"
            );
        }
        if (request.lastName() == null || request.lastName().isBlank()) {
            throw CustomResponseException.badRequest("Last name is required");
        }
        if (request.firstName() == null || request.firstName().isBlank()) {
            throw CustomResponseException.badRequest("First name is required");
        }
        if (request.firstName().length() > 100) {
            throw CustomResponseException.badRequest(
                    "First name must not exceed 100 characters"
            );
        }
        if (userRepository.existsByEmail(email)) {
            throw CustomResponseException.resourceAlreadyExists(
                    "Email is already registered"
            );
        }

        User user = new User();

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);

        User savedUser = userRepository.save(user);

        return toResponse(savedUser);
    }


    // =========================
    // LOGIN
    // =========================

    public LoginResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        email,
                        request.password()
                )
        );

        User user = userRepository.findByEmail(email)
                .orElseThrow(CustomResponseException::badCredentials);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw CustomResponseException.badCredentials();
        }

        // Require OTP when 2FA is enabled.
        if (user.isTwoFactorEnabled()) {

            return LoginResponse.challenge(
                    generateChallengeToken(user)
            );
        }

        return issueTokens(user);
    }


    // =========================
    // VERIFY TWO FACTOR
    // =========================

    public LoginResponse verifyTwoFactor(
            String challengeToken,
            String code
    ) {

        Jwt challenge;

        try {

            challenge = jwtDecoder.decode(challengeToken);

        } catch (JwtException exception) {

            throw CustomResponseException.badCredentials();
        }

        // Verify token purpose.
        if (!TWO_FACTOR_PURPOSE.equals(
                challenge.getClaimAsString("purpose")
        )) {

            throw CustomResponseException.badCredentials();
        }

        // Verify token type.
        if (!CHALLENGE_TOKEN_TYPE.equals(
                challenge.getClaimAsString("token_type")
        )) {

            throw CustomResponseException.badCredentials();
        }

        // Extract user ID.
        UUID userId;

        try {

            userId = UUID.fromString(challenge.getSubject());

        } catch (Exception exception) {

            throw CustomResponseException.badCredentials();
        }

        // Load user.
        User user = userRepository.findById(userId)
                .orElseThrow(CustomResponseException::badCredentials);

        // Verify account status and 2FA configuration.
        if (!user.isEnabled()
                || !user.isTwoFactorEnabled()
                || user.getTwoFactorSecret() == null
                || user.getTwoFactorSecret().isBlank()) {
            throw CustomResponseException.badCredentials();
        }

        // Verify TOTP code.
        if (code == null
                || !code.matches("^[0-9]{6}$")
                || !codeVerifier.isValidCode(
                user.getTwoFactorSecret(),
                code
        )) {

            throw CustomResponseException.badCredentials();
        }

        // Issue tokens only after successful OTP verification.
        return issueTokens(user);
    }


    // =========================
    // ISSUE ACCESS + REFRESH TOKENS
    // =========================

    private LoginResponse issueTokens(User user) {

        String refreshToken =
                refreshTokenService.createRefreshToken(user.getId());

        AuthTokenResponse tokens =
                generateTokenResponse(user, refreshToken);

        return LoginResponse.authenticated(tokens);
    }


    // =========================
    // GENERATE 2FA CHALLENGE TOKEN
    // =========================

    private String generateChallengeToken(User user) {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JWT_ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(CHALLENGE_TOKEN_EXPIRATION))
                .subject(user.getId().toString())
                .claim("purpose", TWO_FACTOR_PURPOSE)
                .claim("token_type", CHALLENGE_TOKEN_TYPE)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(claims)
        ).getTokenValue();
    }


    // =========================
    // REFRESH TOKEN
    // =========================

    public AuthTokenResponse refresh(String rawRefreshToken) {

        User user = refreshTokenService.validateRefreshToken(
                rawRefreshToken
        );

        refreshTokenService.revokeRefreshToken(rawRefreshToken);

        String newRefreshToken =
                refreshTokenService.createRefreshToken(user.getId());

        return generateTokenResponse(user, newRefreshToken);
    }


    // =========================
    // LOGOUT
    // =========================

    public void logout(String refreshToken) {

        refreshTokenService.revokeRefreshToken(refreshToken);
    }


    // =========================
    // LOGOUT ALL
    // =========================

    public void logoutAll(UUID userId) {

        refreshTokenService.revokeAllUserTokens(userId);
    }


    // =========================
    // GENERATE ACCESS TOKEN
    // =========================

    private AuthTokenResponse generateTokenResponse(
            User user,
            String refreshToken
    ) {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JWT_ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ACCESS_TOKEN_EXPIRATION))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim("token_type", ACCESS_TOKEN_TYPE)
                .build();

        String accessToken = jwtEncoder.encode(
                JwtEncoderParameters.from(claims)
        ).getTokenValue();

        return new AuthTokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                ACCESS_TOKEN_EXPIRATION,
                refreshTokenExpiration
        );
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