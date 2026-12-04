package com.kulikov.conference_app.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.kulikov.conference_app.auth.JwtService;
import com.kulikov.conference_app.model.person.Person;
import com.kulikov.conference_app.repositories.PersonRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Тесты JWT-токенов (хранилище в памяти)
 */
@SpringBootTest
public class JwtTests {

    @Autowired
    private WebApplicationContext _context;
    @Autowired
    private JwtEncoder _encoder;
    @Autowired
    private JwtDecoder _decoder;
    @Autowired
    private PersonRepository _personRepository;

    private MockMvc _mvc;
    private Person _organizer; // первый организатор (создаётся при старте)

    @BeforeEach
    void setUp() {
        _mvc = MockMvcBuilders.webAppContextSetup(_context).apply(springSecurity()).build();
        _organizer = _personRepository.findByEmail("organizer@example.com").orElseThrow();
    }

    private ResultActions getOrganizerList(String authorization) throws Exception {
        return _mvc.perform(get("/organizer/applications").header("Authorization", authorization));
    }

    @Test
    void test_issue_containsIdAndRole() {
        String token = new JwtService(_encoder, Clock.systemUTC(), 60).issue(_organizer);

        Jwt jwt = _decoder.decode(token);

        assertEquals(_organizer.getId(), jwt.getSubject());
        assertEquals("ORGANIZER", jwt.getClaimAsString("role"));
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void test_validToken_ok() throws Exception {
        String token = new JwtService(_encoder, Clock.systemUTC(), 60).issue(_organizer);

        getOrganizerList("Bearer " + token).andExpect(status().isOk());
    }

    @Test
    void test_expiredToken_unauthorized() throws Exception {
        // токен выпущен в 2020 году
        Clock past = Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), ZoneOffset.UTC);
        String token = new JwtService(_encoder, past, 60).issue(_organizer);

        getOrganizerList("Bearer " + token).andExpect(status().isUnauthorized());
    }

    @Test
    void test_foreignSignature_unauthorized() throws Exception {
        // токен подписан другим секретом
        byte[] secret = "another-secret-another-secret-123456".getBytes(StandardCharsets.UTF_8);
        JwtEncoder foreign = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(secret, "HmacSHA256")));
        String token = new JwtService(foreign, Clock.systemUTC(), 60).issue(_organizer);

        getOrganizerList("Bearer " + token).andExpect(status().isUnauthorized());
    }

    @Test
    void test_basicAuth_unauthorized() throws Exception {
        String basic = Base64.getEncoder()
                .encodeToString("organizer@example.com:organizer123".getBytes(StandardCharsets.UTF_8));

        getOrganizerList("Basic " + basic).andExpect(status().isUnauthorized());
    }
}
