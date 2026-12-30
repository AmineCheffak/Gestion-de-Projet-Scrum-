package com.axora.auth.controller;

import org.springframework.security.access.AccessDeniedException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import com.axora.auth.dto.user.UserResponse;
import com.axora.auth.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@WebMvcTest(UserController.class)
@Import(UserControllerTest.MethodSecurityTestConfig.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityTestConfig {
    }

    @Test
    void shouldReturnAllUsersWhenAdmin() throws Exception {

        when(userService.findAllUsers()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/users")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturnForbiddenWhenUserIsNotAdmin() throws Exception {

        mockMvc.perform(get("/api/v1/users")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnUnauthorizedWhenNoToken() throws Exception {

        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());
    }


    @Test
    @DisplayName("Should return current user profile when authenticated")
    void shouldReturnCurrentUserWhenAuthenticated() throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/users/me")
                        .with(jwt()
                                .jwt(jwt -> jwt.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());
    }


    @Test
    @DisplayName("Should return unauthorized when accessing current user without token")
    void shouldReturnUnauthorizedWhenAccessingMeWithoutToken() throws Exception {

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }


    @Test
    @DisplayName("Should allow user to access their own profile")
    void shouldAllowUserToAccessOwnProfile() throws Exception {

        UUID userId = UUID.randomUUID();

        UserResponse userResponse = mock(UserResponse.class);

        when(userService.findUserById(userId))
                .thenReturn(mock(UserResponse.class));

        mockMvc.perform(get("/api/v1/users/{id}", userId)
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(userId.toString())
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")
                                )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data").exists());

        verify(userService).findUserById(userId);
    }


    @Test
    @DisplayName("Should forbid user from accessing another user's profile")
    void shouldReturnForbiddenWhenUserAccessesAnotherUserProfile() throws Exception {

        UUID authenticatedUserId = UUID.randomUUID();
        UUID anotherUserId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/users/{id}", anotherUserId)
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(authenticatedUserId.toString())
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")
                                )))
                .andExpect(status().isForbidden());

        verify(userService, never()).findUserById(any(UUID.class));
    }

    @Test
    @DisplayName("Should allow admin to access any user profile")
    void shouldAllowAdminToAccessAnyUserProfile() throws Exception {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        UserResponse userResponse = mock(UserResponse.class);

        when(userService.findUserById(targetUserId))
                .thenReturn(userResponse);

        mockMvc.perform(get("/api/v1/users/{id}", targetUserId)
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(adminId.toString())
                                        .claim("role", "ADMIN"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_ADMIN")
                                )))
                .andExpect(status().isOk());

        verify(userService).findUserById(targetUserId);
    }

    @Test
    @DisplayName("Should forbid regular user from changing user role")
    void shouldReturnForbiddenWhenUserChangesRole() throws Exception {

        UUID userId = UUID.randomUUID();

        mockMvc.perform(patch("/api/v1/users/{id}/role", userId)
                        .with(jwt()
                                .jwt(jwt -> jwt
                                        .subject(userId.toString())
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")
                                ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "role": "ADMIN"
                            }
                            """))
                .andExpect(status().isForbidden());

        verify(userService, never()).updateUserRole(
                any(UUID.class),
                any(),
                any(UUID.class)
        );
    }


    @Test
    @DisplayName("Should allow admin to change another user's role")
    void shouldAllowAdminToChangeAnotherUserRole() throws Exception {

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        UserResponse userResponse = mock(UserResponse.class);

        when(userService.updateUserRole(
                targetUserId,
                com.axora.auth.entity.Role.ADMIN,
                adminId
        )).thenReturn(userResponse);

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .patch("/api/v1/users/{id}/role", targetUserId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject(adminId.toString())
                                                .claim("role", "ADMIN"))
                                        .authorities(
                                                new SimpleGrantedAuthority("ROLE_ADMIN")
                                        ))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                        "role": "ADMIN"
                                    }
                                    """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data").exists());

        verify(userService).updateUserRole(
                targetUserId,
                com.axora.auth.entity.Role.ADMIN,
                adminId
        );
    }

    @Test
    @DisplayName("Should forbid admin from changing their own role")
    void shouldForbidAdminFromChangingOwnRole() throws Exception {

        UUID adminId = UUID.randomUUID();

        doThrow(new AccessDeniedException("You cannot change your own role"))
                .when(userService)
                .updateUserRole(adminId, com.axora.auth.entity.Role.USER, adminId);

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .patch("/api/v1/users/{id}/role", adminId)
                                .with(jwt()
                                        .jwt(jwt -> jwt
                                                .subject(adminId.toString())
                                                .claim("role", "ADMIN"))
                                        .authorities(
                                                new SimpleGrantedAuthority("ROLE_ADMIN")
                                        ))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                        "role": "USER"
                                    }
                                    """)
                )
                .andExpect(status().isForbidden());

        verify(userService).updateUserRole(
                adminId,
                com.axora.auth.entity.Role.USER,
                adminId
        );
    }

}