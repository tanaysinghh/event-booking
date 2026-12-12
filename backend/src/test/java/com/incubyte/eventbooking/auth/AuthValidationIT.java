package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

class AuthValidationIT extends ApiIT {

	static Stream<Arguments> invalidRegistrations() {
		return Stream.of(
				Arguments.of("name", "   "),
				Arguments.of("name", "x".repeat(101)),
				Arguments.of("email", "not-an-email"),
				Arguments.of("email", "a".repeat(250) + "@example.com"),
				Arguments.of("password", "short12"), // 7 characters
				Arguments.of("password", "p".repeat(73)),
				// 30 characters but 90 bytes: BCrypt would silently ignore everything after byte 72.
				Arguments.of("password", "€".repeat(30)));
	}

	@ParameterizedTest(name = "{0} = {1}")
	@MethodSource("invalidRegistrations")
	void anInvalidFieldIs400ValidationFailedNamingThatField(String field, String value) {
		Map<String, Object> body = new HashMap<>(Map.of("name", "Asha", "email", "asha@example.com", "password",
				"s3cret-pass"));
		body.put(field, value);

		var problem = http.post().uri("/api/auth/register").contentType(APPLICATION_JSON).body(body)
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "VALIDATION_FAILED");
		assertThat(fieldsIn(problem)).containsExactly(field);
		assertThat(jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single()).isZero();
	}

	@Test
	void missingFieldsAreAllReported() {
		var problem = http.post().uri("/api/auth/register").contentType(APPLICATION_JSON).body(Map.of())
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(fieldsIn(problem)).containsExactlyInAnyOrder("name", "email", "password");
	}

	@Test
	void theEmailIsStoredTrimmedAndLowerCased() {
		register("  Asha@Example.COM ").expectStatus().isCreated();

		assertThat(jdbc.sql("SELECT email FROM users").query(String.class).single()).isEqualTo("asha@example.com");
	}

	@Test
	void anEmailThatDiffersOnlyInCaseIs409EmailAlreadyRegistered() {
		register("asha@example.com").expectStatus().isCreated();

		var problem = register("Asha@Example.com")
			.expectStatus().isEqualTo(409)
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "EMAIL_ALREADY_REGISTERED");
		assertThat(jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single()).isEqualTo(1);
	}

	@Test
	void loginIgnoresTheCaseOfTheEmail() {
		register("asha@example.com").expectStatus().isCreated();

		http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", " ASHA@example.com", "password", "s3cret-pass"))
			.exchange()
			.expectStatus().isOk();
	}

	@Test
	void loginWithoutAPasswordIs400ValidationFailed() {
		var problem = http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", "asha@example.com"))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "VALIDATION_FAILED");
	}

	private static List<String> fieldsIn(Map<?, ?> problem) {
		return ((List<?>) problem.get("errors")).stream().map(error -> (String) ((Map<?, ?>) error).get("field")).toList();
	}

	private RestTestClient.ResponseSpec register(String email) {
		return http.post().uri("/api/auth/register").contentType(APPLICATION_JSON)
			.body(Map.of("name", "Asha", "email", email, "password", "s3cret-pass"))
			.exchange();
	}

}
