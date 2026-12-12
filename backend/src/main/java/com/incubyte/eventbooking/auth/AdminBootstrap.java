package com.incubyte.eventbooking.auth;

import java.time.Clock;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap {

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final Clock clock;

	public AdminBootstrap(UserRepository users, PasswordEncoder encoder, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.clock = clock;
	}

	public void ensureAdmin(String name, String email, String password) {
		if (email == null || email.isBlank() || password == null || password.isBlank()) {
			return;
		}
		String normalized = email.trim().toLowerCase(Locale.ROOT);
		// Insert-if-absent in one statement: a check-then-insert fails when two instances start together.
		users.insertIfEmailAbsent(name, normalized, encoder.encode(password), Role.ADMIN, clock.instant());
	}

}
