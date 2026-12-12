package com.incubyte.eventbooking.auth;

import java.time.Clock;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final TokenService tokens;

	private final Clock clock;

	public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.clock = clock;
	}

	/** Self-registration always creates a USER; admins exist only through the startup bootstrap (A2). */
	public AuthResult register(String name, String email, String password) {
		User user = users.insert(name, email, encoder.encode(password), Role.USER, clock.instant());
		return new AuthResult(tokens.issue(user), user);
	}

	public AuthResult login(String email, String password) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
