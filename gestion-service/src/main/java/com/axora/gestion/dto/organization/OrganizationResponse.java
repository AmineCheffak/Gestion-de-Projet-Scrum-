package com.axora.gestion.dto.organization;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String type,
        String address,
        String contactEmail,
        String phone,
        Instant createdAt,
        Instant updatedAt
) {
}