package com.axora.auth.repository;

import com.axora.auth.entity.UserImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserImageRepository extends JpaRepository<UserImage, UUID> {

    Optional<UserImage> findByUser_Id(UUID userId);

    boolean existsByUser_Id(UUID userId);
}