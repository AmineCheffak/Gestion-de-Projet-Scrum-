package com.axora.gestion.dto.invitation;

import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(
        UUID id,
        UUID organizationId,
        UUID invitedByUserId,
        String email,
        String role,
        String status,
        Instant expiresAt,
        Instant acceptedAt,
        Instant createdAt,
        String token
) {
    // Constructor without token for cases where token is not included
    public InvitationResponse(UUID id, UUID organizationId, UUID invitedByUserId, String email, String role, String status, Instant expiresAt, Instant acceptedAt, Instant createdAt) {
        this(id, organizationId, invitedByUserId, email, role, status, expiresAt, acceptedAt, createdAt, null);
    }
}