package com.kulikov.conference_app.dto.response;

/**
 * Ответ на вход: токен и данные вошедшего
 */
public record LoginResponse(String token, PersonResponse person) {
}
