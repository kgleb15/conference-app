package com.kulikov.conference_app.controllers;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
public class SecurityTests {

    @Autowired
    private WebApplicationContext _context; // контекст приложения

    private MockMvc _mvc; // виртуальный http сервер

    @BeforeEach
    void setUp() {
        // Создаем mock и добавляем фильтры безопасности
        _mvc = MockMvcBuilders.webAppContextSetup(_context).apply(springSecurity()).build();
    }

    private ResultActions login(String email, String password) throws Exception {
        String json = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
        return _mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Входит и возвращает значение заголовка Authorization */
    private String bearer(String email, String password) throws Exception {
        String response = login(email, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(response);
        assertTrue(m.find());
        return "Bearer " + m.group(1);
    }

    @Test
    void test_noLogin_unauthorized() throws Exception {
        _mvc.perform(get("/applications")).andExpect(status().isUnauthorized());
    }

    @Test
    void test_organizerLogin() throws Exception {
        String token = bearer("organizer@example.com", "organizer123");

        // верный токен
        _mvc.perform(get("/organizer/applications").header("Authorization", token))
                .andExpect(status().isOk());

        // вошёл но в раздел эксперта (403)
        _mvc.perform(get("/expert/applications").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void test_wrongCredentials_unauthorized() throws Exception {
        // неверный пароль (401)
        login("organizer@example.com", "wrong-password").andExpect(status().isUnauthorized());

        // неизвестный email (401)
        login("nobody@example.com", "organizer123").andExpect(status().isUnauthorized());
    }
}
