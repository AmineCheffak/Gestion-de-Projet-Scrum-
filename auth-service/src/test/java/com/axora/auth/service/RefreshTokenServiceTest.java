package com.axora.auth.service;

import com.axora.auth.entity.RefreshToken;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserStatus;
import com.axora.auth.repository.RefreshTokenRepository;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    @Test
    @DisplayName("Should reject expired refresh token")
    void shouldRejectExpiredRefreshToken() {

        String rawToken = "expired-refresh-token";

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setToken("hashed-token");
        refreshToken.setExpiresAt(Instant.now().minusSeconds(60));
        refreshToken.setRevoked(false);

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setStatus(UserStatus.ACTIVE);

        refreshToken.setUser(user);

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.validateRefreshToken(rawToken)
        );

        verify(refreshTokenRepository).findByToken(anyString());
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    @DisplayName("Should reject revoked refresh token")
    void shouldRejectRevokedRefreshToken() {

        String rawToken = "revoked-refresh-token";

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setToken("hashed-token");
        refreshToken.setExpiresAt(Instant.now().plusSeconds(3600));
        refreshToken.setRevoked(true);

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setStatus(UserStatus.ACTIVE);

        refreshToken.setUser(user);

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.validateRefreshToken(rawToken)
        );

        verify(refreshTokenRepository).findByToken(anyString());
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    @DisplayName("Should reject refresh token when user is blocked")
    void shouldRejectRefreshTokenWhenUserIsBlocked() {

        String rawToken = "blocked-user-refresh-token";

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setToken("hashed-token");
        refreshToken.setExpiresAt(Instant.now().plusSeconds(3600));
        refreshToken.setRevoked(false);

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setStatus(UserStatus.BLOCKED);

        refreshToken.setUser(user);

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.validateRefreshToken(rawToken)
        );

        verify(refreshTokenRepository).findByToken(anyString());
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    @DisplayName("Should reject non-existing refresh token")
    void shouldRejectNonExistingRefreshToken() {

        String rawToken = "unknown-refresh-token";

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.validateRefreshToken(rawToken)
        );

        verify(refreshTokenRepository).findByToken(anyString());
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    @DisplayName("Should revoke refresh token successfully")
    void shouldRevokeRefreshTokenSuccessfully() {

        String rawToken = "valid-refresh-token";

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("hashed-token");
        refreshToken.setExpiresAt(Instant.now().plusSeconds(3600));
        refreshToken.setRevoked(false);

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.of(refreshToken));

        refreshTokenService.revokeRefreshToken(rawToken);

        assertTrue(refreshToken.isRevoked());

        verify(refreshTokenRepository).findByToken(anyString());
        verify(refreshTokenRepository).save(refreshToken);
    }

    @Test
    @DisplayName("Should reject revoking non-existing refresh token")
    void shouldRejectRevokingNonExistingRefreshToken() {

        String rawToken = "unknown-refresh-token";

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.revokeRefreshToken(rawToken)
        );

        verify(refreshTokenRepository).findByToken(anyString());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should validate refresh token successfully")
    void shouldValidateRefreshTokenSuccessfully() {

        String rawToken = "valid-refresh-token";

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setStatus(UserStatus.ACTIVE);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("hashed-token");
        refreshToken.setExpiresAt(Instant.now().plusSeconds(3600));
        refreshToken.setRevoked(false);
        refreshToken.setUser(user);

        when(refreshTokenRepository.findByToken(anyString()))
                .thenReturn(Optional.of(refreshToken));

        User result = refreshTokenService.validateRefreshToken(rawToken);

        assertSame(user, result);

        verify(refreshTokenRepository).findByToken(anyString());
    }

    @Test
    @DisplayName("Should create refresh token successfully")
    void shouldCreateRefreshTokenSuccessfully() {

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReflectionTestUtils.setField(
                refreshTokenService,
                "refreshTokenExpiration",
                604800L
        );
        String rawToken = refreshTokenService.createRefreshToken(userId);

        ArgumentCaptor<RefreshToken> captor =
                ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository).save(captor.capture());

        RefreshToken savedToken = captor.getValue();

        assertNotNull(rawToken);
        assertFalse(rawToken.isBlank());

        assertSame(user, savedToken.getUser());
        assertNotNull(savedToken.getToken());
        assertNotEquals(rawToken, savedToken.getToken());
        assertFalse(savedToken.isRevoked());
        assertTrue(savedToken.getExpiresAt().isAfter(Instant.now()));

        verify(userRepository).findById(userId);
    }
    @Test
    @DisplayName("Should reject creating refresh token when user does not exist")
    void shouldRejectCreatingRefreshTokenWhenUserDoesNotExist() {
        UUID userId = UUID.randomUUID();

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> refreshTokenService.createRefreshToken(userId)
        );

        verify(userRepository).findById(userId);

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));
    }
    @Test
    @DisplayName("Should revoke all active refresh tokens for a user")
    void shouldRevokeAllUserTokensSuccessfully() {
        UUID userId = UUID.randomUUID();

        RefreshToken token1 = new RefreshToken();
        token1.setRevoked(false);

        RefreshToken token2 = new RefreshToken();
        token2.setRevoked(false);

        List<RefreshToken> tokens = List.of(token1, token2);

        when(refreshTokenRepository.findAllByUser_IdAndRevokedFalse(userId))
                .thenReturn(tokens);

        refreshTokenService.revokeAllUserTokens(userId);

        assertTrue(token1.isRevoked());
        assertTrue(token2.isRevoked());

        verify(refreshTokenRepository)
                .findAllByUser_IdAndRevokedFalse(userId);

        verify(refreshTokenRepository).saveAll(tokens);
    }
    @Test
    @DisplayName("Should handle revoking all tokens when user has no active tokens")
    void shouldHandleRevokingAllTokensWhenNoneExist() {
        UUID userId = UUID.randomUUID();

        when(refreshTokenRepository.findAllByUser_IdAndRevokedFalse(userId))
                .thenReturn(List.of());

        refreshTokenService.revokeAllUserTokens(userId);

        verify(refreshTokenRepository)
                .findAllByUser_IdAndRevokedFalse(userId);

        verify(refreshTokenRepository).saveAll(List.of());
    }
}