package com.kulikov.conference_app.controllers;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kulikov.conference_app.auth.JwtService;
import com.kulikov.conference_app.dto.request.LoginRequest;
import com.kulikov.conference_app.dto.response.LoginResponse;
import com.kulikov.conference_app.dto.response.PersonResponse;
import com.kulikov.conference_app.model.person.Person;
import com.kulikov.conference_app.services.PersonService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final PersonService _personService;
    private final JwtService _jwtService;

    public AuthController(PersonService personService, JwtService jwtService) {
        this._personService = personService;
        this._jwtService = jwtService;
    }

    /**
     * Вход по email и паролю
     *
     * @param request - email и пароль
     * @return 200 с токеном и данными человека; 401 если email или пароль неверные;
     *         400 если поля пустые
     */
    @PostMapping("/login")
    ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        Optional<Person> person = _personService.authenticate(request.email().trim(), request.password());
        if (person.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        String token = _jwtService.issue(person.get());
        return new ResponseEntity<>(new LoginResponse(token, PersonResponse.from(person.get())), HttpStatus.OK);
    }
}
