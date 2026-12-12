package com.incubyte.eventbooking.auth;

import java.time.Clock;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens, Clock clock) {
	}

	public AuthResult register(String name, String email, String password) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
