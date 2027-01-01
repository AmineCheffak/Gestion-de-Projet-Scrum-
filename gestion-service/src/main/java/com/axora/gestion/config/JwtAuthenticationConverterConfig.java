package com.axora.gestion.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;

@Configuration
public class JwtAuthenticationConverterConfig {

    @Bean
    public Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {

        return jwt -> {

            // Validate token type - reject challenge tokens and unknown token types
            String tokenType = jwt.getClaimAsString("token_type");

            if (!"access".equals(tokenType)) {
                throw new BadCredentialsException(
                        "Invalid token type. Access token required."
                );
            }

            // Extract role
            String role = jwt.getClaimAsString("role");

            List<SimpleGrantedAuthority> authorities =
                    role == null
                            ? List.of()
                            : List.of(
                            new SimpleGrantedAuthority("ROLE_" + role)
                    );

            // Return standard JwtAuthenticationToken (not custom)
            return new JwtAuthenticationToken(jwt, authorities);
        };
    }
}