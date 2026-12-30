package com.axora.auth.controller;

import com.axora.auth.dto.auth.TwoFactorCodeRequest;
import com.axora.auth.dto.auth.TwoFactorSetupResponse;
import com.axora.auth.response.GlobalResponse;
import com.axora.auth.service.TwoFactorService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {

    private final TwoFactorService twoFactorService;

    @PostMapping("/setup")
    public ResponseEntity<GlobalResponse<TwoFactorSetupResponse>> setup(
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());

        TwoFactorSetupResponse response =
                twoFactorService.setup(userId);

        return ResponseEntity.ok(new GlobalResponse<>(response));
    }

    @PostMapping("/enable")
    public ResponseEntity<GlobalResponse<String>> enable(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TwoFactorCodeRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());

        twoFactorService.enable(userId, request.code());

        return ResponseEntity.ok(
                new GlobalResponse<>("Two-factor authentication enabled")
        );
    }

    @PostMapping("/disable")
    public ResponseEntity<GlobalResponse<String>> disable(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TwoFactorCodeRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());

        twoFactorService.disable(userId, request.code());

        return ResponseEntity.ok(
                new GlobalResponse<>("Two-factor authentication disabled")
        );
    }
}