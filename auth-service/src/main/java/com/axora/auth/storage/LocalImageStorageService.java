package com.axora.auth.storage;

import com.axora.auth.response.CustomResponseException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@Slf4j
public class LocalImageStorageService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    private final Path storageDirectory;

    public LocalImageStorageService(
            @Value("${app.storage.upload-dir:./storage}") String uploadDirectory
    ) {
        this.storageDirectory = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize()
                .resolve("users");
    }

    public String store(MultipartFile file) {

        validateFile(file);

        try {
            Files.createDirectories(storageDirectory);

            String extension = detectExtension(file);

            String filename = UUID.randomUUID() + extension;

            Path destination = storageDirectory.resolve(filename).normalize();

            if (!destination.startsWith(storageDirectory)) {
                throw CustomResponseException.badRequest("Invalid file path");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(
                        inputStream,
                        destination,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            return "users/" + filename;

        } catch (IOException exception) {
            log.error("Failed to store profile image", exception);
            throw CustomResponseException.badRequest(
                    "Could not store profile image"
            );
        }
    }

    public Resource load(String storedPath) {

        try {
            Path file = resolvePath(storedPath);

            Resource resource = new UrlResource(file.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                throw CustomResponseException.resourceNotFound(
                        "Profile image not found"
                );
            }

            return resource;

        } catch (IOException exception) {
            throw CustomResponseException.resourceNotFound(
                    "Profile image not found"
            );
        }
    }

    public void delete(String storedPath) {

        if (storedPath == null || storedPath.isBlank()) {
            return;
        }

        try {
            Files.deleteIfExists(resolvePath(storedPath));
        } catch (IOException exception) {
            log.error("Failed to delete image: {}", storedPath, exception);
        }
    }

    private Path resolvePath(String storedPath) {

        Path file = storageDirectory.getParent()
                .resolve(storedPath)
                .normalize();

        if (!file.startsWith(storageDirectory)) {
            throw CustomResponseException.badRequest("Invalid file path");
        }

        return file;
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw CustomResponseException.badRequest("Image is required");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw CustomResponseException.badRequest(
                    "Image size must not exceed 5 MB"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !(contentType.equals("image/jpeg")
                        || contentType.equals("image/png")
                        || contentType.equals("image/webp"))) {

            throw CustomResponseException.badRequest(
                    "Only JPEG, PNG and WebP images are allowed"
            );
        }
    }

    private String detectExtension(MultipartFile file) throws IOException {

        byte[] header = new byte[12];

        try (InputStream inputStream = file.getInputStream()) {

            int bytesRead = inputStream.read(header);

            // JPEG
            if (bytesRead >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF) {
                return ".jpg";
            }

            // PNG
            if (bytesRead >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50
                    && header[2] == 0x4E
                    && header[3] == 0x47) {
                return ".png";
            }

            // WEBP
            if (bytesRead >= 12
                    && new String(header, 0, 4).equals("RIFF")
                    && new String(header, 8, 4).equals("WEBP")) {
                return ".webp";
            }
        }

        throw CustomResponseException.badRequest(
                "Invalid image file content"
        );
    }
}