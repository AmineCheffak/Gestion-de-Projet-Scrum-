package com.axora.gestion.controller;

import com.axora.gestion.dto.membership.MembershipRequest;
import com.axora.gestion.dto.membership.MembershipResponse;
import com.axora.gestion.response.GlobalResponse;
import com.axora.gestion.service.MembershipService;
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
@RequestMapping("/api/v1/organizations/{organizationId}/members")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService membershipService;

    @PostMapping
    public ResponseEntity<GlobalResponse<MembershipResponse>> create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody MembershipRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        MembershipResponse membership = membershipService.create(
                organizationId,
                request.userId(),
                request.role(),
                userId
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new GlobalResponse<>(membership));
    }

    @GetMapping
    public ResponseEntity<GlobalResponse<List<MembershipResponse>>> findAll(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        List<MembershipResponse> memberships = membershipService.findAllByOrganizationResponse(organizationId, userId);

        return ResponseEntity.ok(new GlobalResponse<>(memberships));
    }

    @PatchMapping("/{membershipId}/role")
    public ResponseEntity<GlobalResponse<MembershipResponse>> updateRole(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @RequestParam String role,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        MembershipResponse membership = membershipService.updateRole(membershipId, role, userId);

        return ResponseEntity.ok(new GlobalResponse<>(membership));
    }

    @DeleteMapping("/{membershipId}")
    public ResponseEntity<GlobalResponse<Void>> delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        membershipService.delete(membershipId, userId);

        return ResponseEntity.ok(new GlobalResponse<>(null));
    }
}