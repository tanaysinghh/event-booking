package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;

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

	@Test
	void registerStoresTheEmailTrimmedAndLowerCased() {
		when(users.insert(eq("Asha"), eq("asha@example.com"), anyString(), eq(Role.USER), eq(NOW)))
			.thenAnswer(call -> new User(1, "Asha", "asha@example.com", call.getArgument(2), Role.USER, NOW));

		AuthResult result = service.register("Asha", "  Asha@Example.COM ", "s3cret-pass");

		assertThat(result.user().email()).isEqualTo("asha@example.com");
	}

	@Test
	void registeringAnEmailThatIsAlreadyTakenIsRejected() {
		when(users.insert(anyString(), anyString(), anyString(), any(), any()))
			.thenThrow(new DuplicateKeyException("duplicate key value violates unique constraint \"users_email_uk\""));

		assertThatThrownBy(() -> service.register("Asha", "asha@example.com", "s3cret-pass"))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.EMAIL_ALREADY_REGISTERED));
	}

	@Test
	void loginWithTheRightPasswordReturnsAToken() {
		User asha = new User(1, "Asha", "asha@example.com", encoder.encode("s3cret-pass"), Role.USER, NOW);
		when(users.findByEmail("asha@example.com")).thenReturn(Optional.of(asha));
		when(tokens.issue(asha)).thenReturn(new IssuedToken("signed.jwt", NOW.plusSeconds(3600)));

		AuthResult result = service.login("asha@example.com", "s3cret-pass");

		assertThat(result.user()).isEqualTo(asha);
		assertThat(result.token().value()).isEqualTo("signed.jwt");
	}

	@Test
	void loginWithAWrongPasswordIsRejectedAsInvalidCredentials() {
		User asha = new User(1, "Asha", "asha@example.com", encoder.encode("s3cret-pass"), Role.USER, NOW);
		when(users.findByEmail("asha@example.com")).thenReturn(Optional.of(asha));

		assertThatThrownBy(() -> service.login("asha@example.com", "wrong-pass"))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
	}

	@Test
	void anUnknownEmailStillPaysForAPasswordCheckSoResponseTimeRevealsNothing() {
		PasswordEncoder countingEncoder = mock(PasswordEncoder.class);
		var timedService = new AuthService(users, countingEncoder, tokens, Clock.fixed(NOW, ZoneOffset.UTC));
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> timedService.login("nobody@example.com", "s3cret-pass"))
			.isInstanceOf(ApiException.class);
		verify(countingEncoder).matches(eq("s3cret-pass"), any());
	}

	@Test
	void loginWithAnUnknownEmailIsRejectedTheSameWay() {
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login("nobody@example.com", "s3cret-pass"))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
	}

}
