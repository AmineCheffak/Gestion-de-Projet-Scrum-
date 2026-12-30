package com.axora.auth.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.io.IOException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.UUID;

@Configuration
public class JwtConfig {

    @Value("classpath:keys/private.pem")
    private Resource privateKeyResource;

    @Value("classpath:keys/public.pem")
    private Resource publicKeyResource;

    // Load RSA Public Key
    @Bean
    public RSAPublicKey rsaPublicKey() throws IOException {

        try (var inputStream = publicKeyResource.getInputStream()) {
            return RsaKeyConverters.x509().convert(inputStream);
        }
    }

    // Load RSA Private Key
    @Bean
    public RSAPrivateKey rsaPrivateKey() throws IOException {

        try (var inputStream = privateKeyResource.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(inputStream);
        }
    }

    // Configure JWK Source
    @Bean
    public JWKSource<SecurityContext> jwkSource(
            RSAPublicKey publicKey,
            RSAPrivateKey privateKey
    ) {

        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(UUID.randomUUID().toString())
                .build();

        JWKSet jwkSet = new JWKSet(rsaKey);

        return new ImmutableJWKSet<>(jwkSet);
    }

    // JWT Encoder
    @Bean
    public JwtEncoder jwtEncoder(
            JWKSource<SecurityContext> jwkSource
    ) {

        return new NimbusJwtEncoder(jwkSource);
    }

    // JWT Decoder
    @Bean
    public JwtDecoder jwtDecoder(
            RSAPublicKey publicKey
    ) {

        return NimbusJwtDecoder
                .withPublicKey(publicKey)
                .build();
    }
}
