package com.incubyte.eventbooking.auth;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.incubyte.eventbooking.auth.dto.AuthResponse;
import com.incubyte.eventbooking.auth.dto.LoginRequest;
import com.incubyte.eventbooking.auth.dto.RegisterRequest;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	private final AuthService auth;

	AuthController(AuthService auth) {
		this.auth = auth;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	AuthResponse register(@Valid @RequestBody RegisterRequest request) {
		return AuthResponse.from(auth.register(request.name(), request.email(), request.password()));
	}

	@PostMapping("/login")
	AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return AuthResponse.from(auth.login(request.email(), request.password()));
	}

}
