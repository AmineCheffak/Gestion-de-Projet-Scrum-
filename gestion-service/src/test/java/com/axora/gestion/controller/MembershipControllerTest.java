package com.axora.gestion.controller;

import com.axora.gestion.dto.membership.MembershipRequest;
import com.axora.gestion.dto.membership.MembershipResponse;
import com.axora.gestion.service.MembershipService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MembershipController.class,
        excludeAutoConfiguration = {
                org.springframework.boot.security.oauth2.server.resource.autoconfigure.servlet.OAuth2ResourceServerAutoConfiguration.class
        })
@Import({
        MembershipControllerTest.TestConfig.class,
        com.axora.gestion.config.SecurityConfig.class,
        com.axora.gestion.config.JwtAuthenticationConverterConfig.class
})
class MembershipControllerTest {

    @TestConfiguration
    static class TestConfig {

        @Bean
        @Primary
        public JwtDecoder jwtDecoder() {
            return token -> {
                // Create a test JWT with required claims
                return Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .claim("sub", "295b4ceb-f57f-421c-be9d-483da72e7426")
                        .claim("token_type", "access")
                        .claim("role", "ADMIN")
                        .build();
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private MembershipService membershipService;

    @Test
    @DisplayName("Should create membership successfully")
    void shouldCreateMembershipSuccessfully() throws Exception {

        // Arrange
        UUID organizationId = UUID.randomUUID();
        UUID authenticatedUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        var response = new MembershipResponse(
                UUID.randomUUID(),
                targetUserId,
                organizationId,
                "MEMBER",
                "ACTIVE",
                Instant.now(),
                Instant.now()
        );

        var request = new MembershipRequest(targetUserId, "MEMBER");

        when(membershipService.create(
                eq(organizationId),
                eq(targetUserId),
                eq("MEMBER"),
                eq(authenticatedUserId)
        )).thenReturn(response);

        // Act & Assert
        MvcResult mvcResult = mockMvc.perform(post("/api/v1/organizations/{organizationId}/members", organizationId)
                        .with(jwt().jwt(jwt -> jwt
                                .subject(authenticatedUserId.toString())
                                .claim("token_type", "access")
                                .claim("role", "ADMIN")
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(result -> {
                    System.out.println("=== DEBUG OUTPUT ===");
                    System.out.println("Response status: " + result.getResponse().getStatus());
                    System.out.println("Response body: " + result.getResponse().getContentAsString());
                    if (result.getResolvedException() != null) {
                        System.out.println("Resolved Exception: " + result.getResolvedException().getClass().getName());
                        System.out.println("Exception message: " + result.getResolvedException().getMessage());
                        result.getResolvedException().printStackTrace();
                    }
                    // Also check the cause
                    Throwable cause = result.getResolvedException();
                    while (cause != null && cause.getCause() != null) {
                        cause = cause.getCause();
                        System.out.println("Cause: " + cause.getClass().getName() + " - " + cause.getMessage());
                        cause.printStackTrace();
                    }
                    System.out.println("=== END DEBUG ===");
                })
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userId").value(targetUserId.toString()))
                .andExpect(jsonPath("$.data.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.data.role").value("MEMBER"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();

        verify(membershipService).create(
                eq(organizationId),
                eq(targetUserId),
                eq("MEMBER"),
                eq(authenticatedUserId)
        );
    }
}