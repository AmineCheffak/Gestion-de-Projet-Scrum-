package com.axora.auth.repository;

import com.axora.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByToken(String token);

    List<RefreshToken> findAllByUser_Id(UUID userId);

    List<RefreshToken> findAllByUser_IdAndRevokedFalse(UUID userId);

    boolean existsByToken(String token);

    void deleteAllByUser_Id(UUID userId);
}