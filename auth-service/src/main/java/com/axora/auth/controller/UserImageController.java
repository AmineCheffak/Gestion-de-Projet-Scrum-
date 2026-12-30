package com.axora.auth.controller;

import com.axora.auth.dto.user.UserImageResponse;
import com.axora.auth.response.GlobalResponse;
import com.axora.auth.service.UserImageService;

import lombok.RequiredArgsConstructor;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/me/image")
@RequiredArgsConstructor
public class UserImageController {

    private final UserImageService userImageService;

    // UPLOAD OR UPDATE PROFILE IMAGE
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GlobalResponse<UserImageResponse>> upload(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID userId = getUserId(jwt);

        UserImageResponse image = userImageService.upload(userId, file);

        return ResponseEntity.ok(new GlobalResponse<>(image));
    }

    // GET PROFILE IMAGE INFORMATION
    @GetMapping
    public ResponseEntity<GlobalResponse<UserImageResponse>> getImage(
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID userId = getUserId(jwt);

        UserImageResponse image = userImageService.getImage(userId);

        return ResponseEntity.ok(new GlobalResponse<>(image));
    }

    // GET ACTUAL IMAGE FILE
    @GetMapping("/file")
    public ResponseEntity<Resource> getImageFile(
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID userId = getUserId(jwt);

        Resource image = userImageService.getImageFile(userId);

        MediaType mediaType = MediaTypeFactory.getMediaType(image)
                .orElse(MediaType.APPLICATION_OCTET_STREAM);

        return ResponseEntity.ok()
                .contentType(mediaType)
                .body(image);
    }

    // DELETE PROFILE IMAGE
    @DeleteMapping
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt
    ) {

        UUID userId = getUserId(jwt);

        userImageService.delete(userId);

        return ResponseEntity.noContent().build();
    }

    private UUID getUserId(Jwt jwt) {

        if (jwt == null || jwt.getSubject() == null) {
            throw new AccessDeniedException("Invalid authentication");
        }

        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException("Invalid user ID in token");
        }
    }
}