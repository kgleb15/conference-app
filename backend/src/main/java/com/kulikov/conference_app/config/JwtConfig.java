package com.kulikov.conference_app.config;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Настройки подписи и проверки JWT
 */
@Configuration
public class JwtConfig {

    private final SecretKey _key;

    public JwtConfig(@Value("${conference.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("conference.jwt.secret должен быть не короче 32 байт");
        }
        this._key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    /**
     * Подписывает токены
     */
    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(_key));
    }

    /**
     * Проверяет подпись и срок действия токенов
     */
    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(_key).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
