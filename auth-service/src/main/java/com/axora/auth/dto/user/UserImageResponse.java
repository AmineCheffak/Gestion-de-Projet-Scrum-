package com.axora.auth.dto.user;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserImageResponse(
        UUID id,
        UUID userId,
        String url,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}