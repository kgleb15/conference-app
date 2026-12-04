package com.kulikov.conference_app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.kulikov.conference_app.model.person.Person;

/**
 * Выпускает JWT токены для вошедших людей
 */
@Service
public class JwtService {

    private final JwtEncoder _encoder;
    private final Clock _clock;
    private final long _ttlMinutes;

    public JwtService(JwtEncoder encoder, Clock clock, @Value("${conference.jwt.ttl-minutes:60}") long ttlMinutes) {
        this._encoder = encoder;
        this._clock = clock;
        this._ttlMinutes = ttlMinutes;
    }

    /**
     * Выпускает токен для человека
     *
     * @param person - человек, который вошёл
     * @return строка токена
     */
    public String issue(Person person) {
        Instant now = _clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(person.getId())
                .claim("role", person.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(_ttlMinutes)))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return _encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
