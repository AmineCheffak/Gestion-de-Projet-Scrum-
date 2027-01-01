package com.axora.gestion.controller;

import com.axora.gestion.dto.organization.OrganizationRequest;
import com.axora.gestion.dto.organization.OrganizationResponse;
import com.axora.gestion.response.GlobalResponse;
import com.axora.gestion.service.OrganizationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    // =========================
    // CREATE ORGANIZATION
    // =========================

    @PostMapping
    public ResponseEntity<GlobalResponse<OrganizationResponse>> create(
            @Valid @RequestBody OrganizationRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        UUID creatorId = UUID.fromString(jwt.getSubject());

        OrganizationResponse saved = organizationService.create(
                request,
                creatorId
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new GlobalResponse<>(saved));
    }

    // =========================
    // GET ORGANIZATION BY ID
    // =========================

    @GetMapping("/{id}")
    public ResponseEntity<GlobalResponse<OrganizationResponse>> findById(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        OrganizationResponse organization =
                organizationService.findById(id, userId);

        return ResponseEntity.ok(
                new GlobalResponse<>(organization)
        );
    }

    // =========================
    // GET CURRENT USER ORGANIZATIONS
    // =========================

    @GetMapping
    public ResponseEntity<GlobalResponse<List<OrganizationResponse>>> findAll(
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        List<OrganizationResponse> organizations =
                organizationService.findUserOrganizations(userId);

        return ResponseEntity.ok(
                new GlobalResponse<>(organizations)
        );
    }

    // =========================
    // UPDATE ORGANIZATION
    // =========================

    @PutMapping("/{id}")
    public ResponseEntity<GlobalResponse<OrganizationResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        OrganizationResponse updated =
                organizationService.update(id, request, userId);

        return ResponseEntity.ok(
                new GlobalResponse<>(updated)
        );
    }

    // =========================
    // DELETE ORGANIZATION
    // =========================

    @DeleteMapping("/{id}")
    public ResponseEntity<GlobalResponse<Void>> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        organizationService.delete(id, userId);

        return ResponseEntity.ok(
                new GlobalResponse<>(null)
        );
    }
}
