package com.axora.gestion.controller;

import com.axora.gestion.dto.invitation.InvitationRequest;
import com.axora.gestion.dto.invitation.InvitationResponse;
import com.axora.gestion.response.GlobalResponse;
import com.axora.gestion.service.InvitationService;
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
@RequestMapping("/api/v1/organizations/{organizationId}/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final InvitationService invitationService;

    @PostMapping
    public ResponseEntity<GlobalResponse<InvitationResponse>> create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody InvitationRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        InvitationResponse invitation = invitationService.create(
                organizationId,
                userId,
                request.email(),
                request.role()
        );

        return new ResponseEntity<>(new GlobalResponse<>(invitation),HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<GlobalResponse<List<InvitationResponse>>> findAll(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        List<InvitationResponse> invitations = invitationService.findAllByOrganizationResponse(organizationId, userId);

        return new ResponseEntity<>(new GlobalResponse<>(invitations),HttpStatus.OK);
    }

    /**
     * Accept invitation using token (public endpoint for invited users).
     * Does not require organization membership - the token itself authorizes.
     */
    @PostMapping("/accept")
    public ResponseEntity<GlobalResponse<InvitationResponse>> acceptByToken(
            @RequestParam String token) {

        InvitationResponse invitation = invitationService.acceptByToken(token);

        return new ResponseEntity<>(new GlobalResponse<>(invitation),HttpStatus.OK);
    }

    @PatchMapping("/{invitationId}/cancel")
    public ResponseEntity<GlobalResponse<InvitationResponse>> cancel(
            @PathVariable UUID organizationId,
            @PathVariable UUID invitationId,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        InvitationResponse invitation = invitationService.cancel(invitationId, userId);

        return new ResponseEntity<>(new GlobalResponse<>(invitation),HttpStatus.OK);
    }
}