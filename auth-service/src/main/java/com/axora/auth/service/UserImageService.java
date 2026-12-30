package com.axora.auth.service;

import com.axora.auth.dto.user.UserImageResponse;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserImage;
import com.axora.auth.repository.UserImageRepository;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;
import com.axora.auth.storage.LocalImageStorageService;

import lombok.RequiredArgsConstructor;

import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserImageService {

    private static final String IMAGE_URL =
            "/api/v1/users/me/image/file";

    private final UserImageRepository userImageRepository;
    private final UserRepository userRepository;
    private final LocalImageStorageService storageService;

    @Transactional
    public UserImageResponse upload(UUID userId, MultipartFile file) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "User not found"
                        )
                );

        UserImage image = userImageRepository.findByUser_Id(userId)
                .orElseGet(UserImage::new);

        String oldPath = image.getUrl();

        String newPath = storageService.store(file);

        image.setUser(user);
        image.setUrl(newPath);

        UserImage savedImage = userImageRepository.save(image);

        if (oldPath != null && !oldPath.equals(newPath)) {
            storageService.delete(oldPath);
        }

        return toResponse(savedImage);
    }

    @Transactional(readOnly = true)
    public UserImageResponse getImage(UUID userId) {

        UserImage image = findImage(userId);

        return toResponse(image);
    }

    @Transactional(readOnly = true)
    public Resource getImageFile(UUID userId) {

        UserImage image = findImage(userId);

        return storageService.load(image.getUrl());
    }

    @Transactional
    public void delete(UUID userId) {

        UserImage image = findImage(userId);

        userImageRepository.delete(image);

        storageService.delete(image.getUrl());
    }

    private UserImage findImage(UUID userId) {

        return userImageRepository.findByUser_Id(userId)
                .orElseThrow(() ->
                        CustomResponseException.resourceNotFound(
                                "Profile image not found"
                        )
                );
    }

    private UserImageResponse toResponse(UserImage image) {

        return new UserImageResponse(
                image.getId(),
                image.getUser().getId(),
                IMAGE_URL,
                image.getCreatedAt(),
                image.getUpdatedAt()
        );
    }
}