package com.axora.gestion.dto.membership;

import java.time.Instant;
import java.util.UUID;

public record MembershipResponse(
        UUID id,
        UUID userId,
        UUID organizationId,
        String role,
        String status,
        Instant joinedAt,
        Instant createdAt
) {
}