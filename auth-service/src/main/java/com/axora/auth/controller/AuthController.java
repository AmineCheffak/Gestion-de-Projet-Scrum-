package com.axora.auth.controller;

import com.axora.auth.dto.auth.AuthTokenResponse;
import com.axora.auth.dto.auth.LoginRequest;
import com.axora.auth.dto.auth.LoginResponse;
import com.axora.auth.dto.auth.RefreshTokenRequest;
import com.axora.auth.dto.auth.TwoFactorVerifyRequest;
import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.response.GlobalResponse;
import com.axora.auth.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // REGISTER

    @PostMapping("/register")
    public ResponseEntity<GlobalResponse<UserResponse>> register(
            @Valid @RequestBody CreateUserRequest request
    ) {

        UserResponse user = authService.register(request);

        return new ResponseEntity<>(
                new GlobalResponse<>(user),
                HttpStatus.CREATED
        );
    }

    // LOGIN

    @PostMapping("/login")
    public ResponseEntity<GlobalResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request
    ) {

        LoginResponse response = authService.login(request);

        return ResponseEntity.ok(
                new GlobalResponse<>(response)
        );
    }

    // VERIFY 2FA

    @PostMapping("/2fa/verify")
    public ResponseEntity<GlobalResponse<LoginResponse>> verifyTwoFactor(
            @Valid @RequestBody TwoFactorVerifyRequest request
    ) {

        LoginResponse response = authService.verifyTwoFactor(
                request.challengeToken(),
                request.code()
        );

        return ResponseEntity.ok(
                new GlobalResponse<>(response)
        );
    }

    // REFRESH TOKEN

    @PostMapping("/refresh")
    public ResponseEntity<GlobalResponse<AuthTokenResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request
    ) {

        AuthTokenResponse response = authService.refresh(request.refreshToken());

        return ResponseEntity.ok(
                new GlobalResponse<>(response)
        );
    }

    // LOGOUT

    @PostMapping("/logout")
    public ResponseEntity<GlobalResponse<Void>> logout(
            @Valid @RequestBody RefreshTokenRequest request
    ) {

        authService.logout(request.refreshToken());

        return ResponseEntity.ok(
                new GlobalResponse<>(null)
        );
    }

    // LOGOUT ALL (requires authentication)

    @PostMapping("/logout/all")
    public ResponseEntity<GlobalResponse<Void>> logoutAll(
            @AuthenticationPrincipal Jwt jwt
    ) {

        String userId = jwt.getSubject();
        authService.logoutAll(java.util.UUID.fromString(userId));

        return ResponseEntity.ok(
                new GlobalResponse<>(null)
        );
    }
}