package com.axora.auth.service;


import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.util.ReflectionTestUtils;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import com.axora.auth.repository.UserRepository;
import com.axora.auth.response.CustomResponseException;
import dev.samstevens.totp.code.CodeVerifier;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.axora.auth.dto.auth.*;
import com.axora.auth.dto.user.CreateUserRequest;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.entity.Role;
import com.axora.auth.entity.User;
import com.axora.auth.entity.UserStatus;
import com.axora.auth.service.UserEventPublisher;
import com.axora.auth.service.UserService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private CodeVerifier codeVerifier;

    @Mock
    private UserService userService;

    @Mock
    private UserEventPublisher userEventPublisher;

    @InjectMocks
    private AuthService authService;

    private static final ValidatorFactory factory =
            Validation.buildDefaultValidatorFactory();

    private final Validator validator = factory.getValidator();

    @Test
    @DisplayName("Should register a new user successfully")
    void shouldRegisterUserSuccessfully() {

        CreateUserRequest request = new CreateUserRequest(
                "John",
                "Doe",
                "JOHN@EXAMPLE.COM",
                "Password123!"
        );

        User savedUser = new User();
        savedUser.setId(UUID.randomUUID());
        savedUser.setFirstName("John");
        savedUser.setLastName("Doe");
        savedUser.setEmail("john@example.com");
        savedUser.setPasswordHash("encoded-password");
        savedUser.setRole(Role.USER);
        savedUser.setStatus(UserStatus.ACTIVE);

        UserResponse expectedResponse = new UserResponse(
                savedUser.getId(),
                savedUser.getFirstName(),
                savedUser.getLastName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.getStatus(),
                savedUser.getCreatedAt(),
                savedUser.getUpdatedAt()
        );

        when(userService.createUser(any(CreateUserRequest.class)))
                .thenReturn(expectedResponse);

        UserResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("john@example.com", response.email());
        assertEquals(Role.USER, response.role());
        assertEquals(UserStatus.ACTIVE, response.status());

        verify(userService).createUser(any(CreateUserRequest.class));
    }

    @Test
    @DisplayName("Should reject registration with an existing email")
    void shouldRejectExistingEmail() {

        CreateUserRequest request = new CreateUserRequest(
                "John",
                "Doe",
                "JOHN@EXAMPLE.COM",
                "Password123!"
        );

        when(userService.createUser(any(CreateUserRequest.class)))
                .thenThrow(CustomResponseException.resourceAlreadyExists("Email is already registered"));

        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userService).createUser(any(CreateUserRequest.class));

        verify(userRepository, never())
                .save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Should reject blank email during registration")
    void shouldRejectBlankEmail() {

        CreateUserRequest request = new CreateUserRequest(
                "Jane",
                "Smith",
                "   ",
                "Password123!"
        );

        assertThrows(
                Exception.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject invalid email format")
    void shouldRejectInvalidEmailFormat() {

        CreateUserRequest request = new CreateUserRequest(
                "Jane",
                "Smith",
                "invalid-email",
                "Password123!"
        );

        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectShortPassword() {
        // Arrange
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "1234567"
        );

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }


    @Test
    void shouldRejectLongPassword() {
        // Arrange
        String longPassword = "a".repeat(101);

        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                longPassword
        );

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectBlankFirstName() {
        // Arrange
        CreateUserRequest request = new CreateUserRequest(
                "   ",
                "Cheffak",
                "amine@example.com",
                "Password123"
        );

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectBlankLastName() {
        // Arrange
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "   ",
                "amine@example.com",
                "Password123"
        );

        // Act & Assert
        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }


    @Test
    void shouldRejectLongFirstName() {
        String longFirstName = "A".repeat(101);

        CreateUserRequest request = new CreateUserRequest(
                longFirstName,
                "Cheffak",
                "amine@example.com",
                "Password123"
        );

        assertThrows(
                CustomResponseException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectLongLastName() {
        String longLastName = "A".repeat(101);

        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                longLastName,
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("lastName")));

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }
    @Test
    void shouldAcceptMaximumLengthLastName() {
        String lastName = "A".repeat(100);

        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                lastName,
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
    }
    @Test
    void shouldAcceptMaximumLengthFirstName() {
        String firstName = "A".repeat(100);

        CreateUserRequest request = new CreateUserRequest(
                firstName,
                "Cheffak",
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
    }
    @Test
    void shouldRejectWhitespaceOnlyLastName() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "   ",
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("lastName")));
    }

    @Test
    void shouldRejectWhitespaceOnlyFirstName() {
        CreateUserRequest request = new CreateUserRequest(
                "   ",
                "Cheffak",
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("firstName")));
    }
    @Test
    void shouldAcceptValidEmail() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
    }
    @Test
    void shouldRejectBlankEmailInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "   ",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("email")));
    }
    @Test
    void shouldRejectInvalidEmailFormatInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine-invalid-email",
                "Password123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("email")));
    }
    @Test
    void shouldRejectShortPasswordInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "Pass12"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }
    @Test
    void shouldRejectLongPasswordInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "A".repeat(101)
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }

    @Test
    void shouldAcceptMaximumLengthPasswordInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "A".repeat(100)
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertFalse(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }

    @Test
    void shouldRejectWhitespaceOnlyPasswordInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "        "
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }
    @Test
    void shouldAcceptValidCreateUserRequest() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                "StrongPassword123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
    }
    @Test
    void shouldRejectNullFirstNameInDto() {
        CreateUserRequest request = new CreateUserRequest(
                null,
                "Cheffak",
                "amine@example.com",
                "StrongPassword123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("firstName")));
    }

    @Test
    void shouldRejectNullLastNameInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                null,
                "amine@example.com",
                "StrongPassword123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("lastName")));
    }

    @Test
    void shouldRejectNullEmailInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                null,
                "StrongPassword123"
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("email")));
    }

    @Test
    void shouldRejectNullPasswordInDto() {
        CreateUserRequest request = new CreateUserRequest(
                "Amine",
                "Cheffak",
                "amine@example.com",
                null
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")));
    }
    @Test
    void shouldRejectAllNullFieldsInDto() {
        CreateUserRequest request = new CreateUserRequest(
                null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<CreateUserRequest>> violations =
                validator.validate(request);

        assertEquals(4, violations.size());
    }
    @Test
    void shouldRejectLoginWhenAuthenticationFails() {

        LoginRequest request = new LoginRequest(
                "amine@example.com",
                "WrongPassword123"
        );

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verify(authenticationManager).authenticate(any());
        verifyNoInteractions(refreshTokenService);
    }
    @Test
    void shouldRejectLoginWhenUserIsInactive() {

        LoginRequest request = new LoginRequest(
                "amine@example.com",
                "Password123"
        );

        User user = new User();
        user.setEmail("amine@example.com");
        user.setStatus(UserStatus.INACTIVE);

        when(userRepository.findByEmail("amine@example.com"))
                .thenReturn(Optional.of(user));

        assertThrows(
                CustomResponseException.class,
                () -> authService.login(request)
        );

        verify(authenticationManager).authenticate(any());
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void shouldRejectLoginWhenUserDoesNotExist() {

        LoginRequest request = new LoginRequest(
                "amine@example.com",
                "Password123"
        );

        when(userRepository.findByEmail("amine@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                CustomResponseException.class,
                () -> authService.login(request)
        );

        verify(authenticationManager).authenticate(any());
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void shouldLoginSuccessfullyWhenTwoFactorIsDisabled() {

        UUID userId = UUID.randomUUID();

        LoginRequest request = new LoginRequest(
                "amine@example.com",
                "Password123"
        );

        User user = new User();
        user.setId(userId);
        user.setEmail("amine@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(false);

        Jwt jwt = Jwt.withTokenValue("mock-access-token")
                .header("alg", "RS256")
                .claim("sub", userId.toString())
                .build();

        when(userRepository.findByEmail("amine@example.com"))
                .thenReturn(Optional.of(user));

        when(refreshTokenService.createRefreshToken(userId))
                .thenReturn("mock-refresh-token");

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);

        ReflectionTestUtils.setField(
                authService,
                "refreshTokenExpiration",
                604800L
        );

        LoginResponse response = authService.login(request);

        assertNotNull(response);
        assertFalse(response.requiresTwoFactor());
        assertNull(response.challengeToken());

        assertEquals("mock-access-token", response.accessToken());
        assertEquals("mock-refresh-token", response.refreshToken());
        assertEquals("Bearer", response.tokenType());

        assertEquals(900L, response.expiresIn());
        assertEquals(604800L, response.refreshExpiresIn());

        verify(authenticationManager).authenticate(any());
        verify(userRepository).findByEmail("amine@example.com");
        verify(refreshTokenService).createRefreshToken(userId);
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }

    @Test
    void shouldReturnTwoFactorChallengeWhenTwoFactorIsEnabled() {

        UUID userId = UUID.randomUUID();

        LoginRequest request = new LoginRequest(
                "amine@example.com",
                "Password123"
        );

        User user = new User();
        user.setId(userId);
        user.setEmail("amine@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);

        Jwt challengeJwt = Jwt.withTokenValue("mock-challenge-token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .subject(userId.toString())
                .build();

        when(userRepository.findByEmail("amine@example.com"))
                .thenReturn(Optional.of(user));

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(challengeJwt);

        LoginResponse response = authService.login(request);

        assertNotNull(response);
        assertTrue(response.requiresTwoFactor());

        assertEquals("mock-challenge-token", response.challengeToken());

        assertNull(response.accessToken());
        assertNull(response.refreshToken());

        verify(authenticationManager).authenticate(any());
        verify(userRepository).findByEmail("amine@example.com");
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName("Should reject invalid two-factor authentication code")
    void shouldRejectInvalidTwoFactorCode() {

        // Arrange
        String challengeToken = "valid-challenge-token";
        String invalidCode = "123456";

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("TEST_SECRET");

        Jwt challengeJwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode(challengeToken))
                .thenReturn(challengeJwt);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(codeVerifier.isValidCode("TEST_SECRET", invalidCode))
                .thenReturn(false);

        // Act & Assert
        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(
                        challengeToken,
                        invalidCode
                )
        );
    }


    @Test
    @DisplayName("Should reject malformed two-factor authentication code")
    void shouldRejectMalformedTwoFactorCode() {

        String challengeToken = "valid-challenge-token";
        String malformedCode = "1234";

        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("TEST_SECRET");

        Jwt challengeJwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode(challengeToken))
                .thenReturn(challengeJwt);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(
                        challengeToken,
                        malformedCode
                )
        );

        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject invalid two-factor challenge token")
    void shouldRejectInvalidTwoFactorChallengeToken() {

        String invalidChallengeToken = "invalid-token";
        String code = "123456";

        when(jwtDecoder.decode(invalidChallengeToken))
                .thenThrow(new JwtException("Invalid token"));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(
                        invalidChallengeToken,
                        code
                )
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor challenge token with invalid purpose")
    void shouldRejectTwoFactorChallengeTokenWithInvalidPurpose() {

        String challengeToken = "valid-jwt-token";
        String code = "123456";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .claim("purpose", "wrong-purpose")
                .claim("token_type", "challenge")
                .build();

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, code)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor challenge token with invalid token type")
    void shouldRejectTwoFactorChallengeTokenWithInvalidTokenType() {

        String challengeToken = "valid-jwt-token";
        String code = "123456";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "access")
                .build();

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, code)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor challenge token with invalid subject")
    void shouldRejectTwoFactorChallengeTokenWithInvalidSubject() {

        String challengeToken = "valid-jwt-token";
        String code = "123456";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject("not-a-valid-uuid")
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, code)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor challenge when user does not exist")
    void shouldRejectTwoFactorChallengeWhenUserDoesNotExist() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";
        String code = "123456";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, code)
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor challenge when 2FA is disabled")
    void shouldRejectTwoFactorChallengeWhenTwoFactorIsDisabled() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(false);

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor challenge when secret is null")
    void shouldRejectTwoFactorChallengeWhenSecretIsNull() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret(null);

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor challenge when user is disabled")
    void shouldRejectTwoFactorChallengeWhenUserIsDisabled() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("TEST_SECRET");
        user.setStatus(UserStatus.INACTIVE);

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject empty two-factor code")
    void shouldRejectEmptyTwoFactorCode() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("TEST_SECRET");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject whitespace-only two-factor code")
    void shouldRejectWhitespaceOnlyTwoFactorCode() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("TEST_SECRET");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "      ")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor code containing letters")
    void shouldRejectTwoFactorCodeContainingLetters() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("test-secret");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "12AB56")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }

    @Test
    @DisplayName("Should reject two-factor code longer than six digits")
    void shouldRejectTwoFactorCodeLongerThanSixDigits() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("test-secret");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "1234567")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor code containing special characters")
    void shouldRejectTwoFactorCodeContainingSpecialCharacters() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("test-secret");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "12@#56")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor verification when secret is null")
    void shouldRejectTwoFactorVerificationWhenSecretIsNull() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret(null);

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor verification when secret is empty")
    void shouldRejectTwoFactorVerificationWhenSecretIsEmpty() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should reject two-factor verification when user account is disabled")
    void shouldRejectTwoFactorVerificationWhenUserIsDisabled() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setStatus(UserStatus.INACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("JBSWY3DPEHPK3PXP");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(
                Exception.class,
                () -> authService.verifyTwoFactor(challengeToken, "123456")
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(codeVerifier);
    }
    @Test
    @DisplayName("Should verify two-factor authentication successfully")
    void shouldVerifyTwoFactorSuccessfully() {

        UUID userId = UUID.randomUUID();
        String challengeToken = "valid-jwt-token";
        String code = "123456";

        Jwt jwt = Jwt.withTokenValue(challengeToken)
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("purpose", "2fa_challenge")
                .claim("token_type", "challenge")
                .build();

        User user = new User();
        user.setId(userId);
        user.setEmail("amine@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("JBSWY3DPEHPK3PXP");

        when(jwtDecoder.decode(challengeToken)).thenReturn(jwt);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(codeVerifier.isValidCode(
                user.getTwoFactorSecret(), code
        )).thenReturn(true);

        when(refreshTokenService.createRefreshToken(userId))
                .thenReturn("valid-refresh-token");

        ReflectionTestUtils.setField(
                authService,
                "refreshTokenExpiration",
                604800L
        );

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(Jwt.withTokenValue("valid-access-token")
                        .header("alg", "RS256")
                        .claim("sub", userId.toString())
                        .claim("email", "amine@example.com")
                        .claim("role", "USER")
                        .claim("token_type", "access")
                        .build());
        LoginResponse response = authService.verifyTwoFactor(
                challengeToken,
                code
        );

        assertNotNull(response);
        assertFalse(response.requiresTwoFactor());
        assertEquals("valid-access-token", response.accessToken());
        assertEquals("valid-refresh-token", response.refreshToken());
        assertEquals("Bearer", response.tokenType());

        verify(jwtDecoder).decode(challengeToken);
        verify(userRepository).findById(userId);
        verify(codeVerifier).isValidCode(
                user.getTwoFactorSecret(), code
        );
        verify(refreshTokenService).createRefreshToken(userId);
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }
    @Test
    @DisplayName("Should reject expired two-factor challenge token")
    void shouldRejectExpiredTwoFactorChallengeToken() {

        String challengeToken = "expired-challenge-token";

        when(jwtDecoder.decode(challengeToken))
                .thenThrow(new JwtException("Token has expired"));

        assertThrows(
                CustomResponseException.class,
                () -> authService.verifyTwoFactor(
                        challengeToken,
                        "123456"
                )
        );

        verify(jwtDecoder).decode(challengeToken);

        verifyNoInteractions(userRepository);
        verifyNoInteractions(codeVerifier);
        verifyNoInteractions(refreshTokenService);
        verifyNoInteractions(jwtEncoder);
    }
    @Test
    @DisplayName("Should refresh tokens successfully")
    void shouldRefreshTokensSuccessfully() {

        UUID userId = UUID.randomUUID();
        String oldRefreshToken = "old-refresh-token";
        String newRefreshToken = "new-refresh-token";

        User user = new User();
        user.setId(userId);
        user.setEmail("amine@example.com");
        user.setRole(Role.USER);
        user.setStatus(UserStatus.ACTIVE);

        when(refreshTokenService.validateRefreshToken(oldRefreshToken))
                .thenReturn(user);

        when(refreshTokenService.createRefreshToken(userId))
                .thenReturn(newRefreshToken);

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(
                        Jwt.withTokenValue("new-access-token")
                                .header("alg", "RS256")
                                .claim("sub", userId.toString())
                                .claim("email", "amine@example.com")
                                .claim("role", "USER")
                                .claim("token_type", "access")
                                .build()
                );

        ReflectionTestUtils.setField(
                authService,
                "refreshTokenExpiration",
                604800L
        );

        AuthTokenResponse response = authService.refresh(oldRefreshToken);

        assertNotNull(response);
        assertEquals("new-access-token", response.accessToken());
        assertEquals(newRefreshToken, response.refreshToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900L, response.expiresIn());
        assertEquals(604800L, response.refreshExpiresIn());

        verify(refreshTokenService).validateRefreshToken(oldRefreshToken);
        verify(refreshTokenService).revokeRefreshToken(oldRefreshToken);
        verify(refreshTokenService).createRefreshToken(userId);
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }
    @Test
    @DisplayName("Should reject refresh when refresh token is invalid")
    void shouldRejectRefreshWhenRefreshTokenIsInvalid() {

        String invalidRefreshToken = "invalid-refresh-token";

        when(refreshTokenService.validateRefreshToken(invalidRefreshToken))
                .thenThrow(CustomResponseException.badCredentials());

        assertThrows(
                CustomResponseException.class,
                () -> authService.refresh(invalidRefreshToken)
        );

        verify(refreshTokenService).validateRefreshToken(invalidRefreshToken);

        verify(refreshTokenService, never())
                .revokeRefreshToken(anyString());

        verify(refreshTokenService, never())
                .createRefreshToken(any(UUID.class));

        verifyNoInteractions(jwtEncoder);
    }
}