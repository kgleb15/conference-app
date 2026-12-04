package com.kulikov.conference_app.auth;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Реализация CurrentUser - id человека берётся из контекста безопасности
 */
@Component
public class SecurityCurrentUser implements CurrentUser {

    /**
     * @return id человека, который вошёл; empty, если запрос без входа
     */
    @Override
    public Optional<String> personId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return Optional.of(token.getName()); // subject токена - id человека
        }
        return Optional.empty();
    }
}
