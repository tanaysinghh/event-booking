package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	@Mock
	private UserRepository users;

	@Mock
	private TokenService tokens;

	// Real encoder at the lowest cost: the test checks hashing, not speed.
	private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

	private AuthService service;

	@BeforeEach
	void setUp() {
		service = new AuthService(users, encoder, tokens, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void registerCreatesAUserRoleAccountWithAHashedPassword() {
		when(users.insert(eq("Asha"), eq("asha@example.com"), anyString(), eq(Role.USER), eq(NOW)))
			.thenAnswer(call -> new User(1, "Asha", "asha@example.com", call.getArgument(2), Role.USER, NOW));
		when(tokens.issue(any())).thenReturn(new IssuedToken("signed.jwt", NOW.plusSeconds(3600)));

		AuthResult result = service.register("Asha", "asha@example.com", "s3cret-pass");

		assertThat(result.user().role()).isEqualTo(Role.USER);
		assertThat(result.user().passwordHash()).isNotEqualTo("s3cret-pass");
		assertThat(encoder.matches("s3cret-pass", result.user().passwordHash())).isTrue();
		assertThat(result.token().value()).isEqualTo("signed.jwt");
	}

}
