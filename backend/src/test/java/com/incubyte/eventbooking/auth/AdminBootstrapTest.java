package com.incubyte.eventbooking.auth;

import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

	@Mock
	private UserRepository users;

	@Test
	void doesNothingWhenTheAdminIsNotConfigured() {
		var bootstrap = new AdminBootstrap(users, new BCryptPasswordEncoder(4),
				Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC));

		bootstrap.ensureAdmin("Admin", null, null);
		bootstrap.ensureAdmin("Admin", "  ", "admin-pass-123");
		bootstrap.ensureAdmin("Admin", "ops@example.com", "");

		verifyNoInteractions(users);
	}

}
