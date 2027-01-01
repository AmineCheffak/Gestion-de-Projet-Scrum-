package com.axora.gestion.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.io.IOException;
import java.security.interfaces.RSAPublicKey;

import org.springframework.security.converter.RsaKeyConverters;

@Configuration
public class JwtConfig {

    private static final String JWT_ISSUER = "axora-auth";

    @Bean
    public RSAPublicKey rsaPublicKey() throws IOException {
        Resource publicKeyResource = new org.springframework.core.io.ClassPathResource("keys/public.pem");
        try (var inputStream = publicKeyResource.getInputStream()) {
            return RsaKeyConverters.x509().convert(inputStream);
        }
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAPublicKey publicKey) {
        return NimbusJwtDecoder
                .withPublicKey(publicKey)
                .jwtProcessorCustomizer(jwtProcessor -> {
                    jwtProcessor.setJWTClaimsSetVerifier((claims, context) -> {
                        // Verify issuer
                        if (!JWT_ISSUER.equals(claims.getIssuer())) {
                            throw new org.springframework.security.oauth2.jwt.BadJwtException("Invalid issuer: " + claims.getIssuer());
                        }
                        // Verify token_type is "access"
                        String tokenType = (String) claims.getClaim("token_type");
                        if (!"access".equals(tokenType)) {
                            throw new org.springframework.security.oauth2.jwt.BadJwtException("Invalid token_type: " + tokenType);
                        }
                    });
                })
                .build();
    }
}