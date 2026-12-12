package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.incubyte.eventbooking.support.ApiIT;

class AuthApiIT extends ApiIT {

	@Test
	void registerReturns201WithATokenAndAlwaysTheUserRole() {
		http.post().uri("/api/auth/register").contentType(APPLICATION_JSON)
			.body(Map.of("name", "Asha", "email", "asha@example.com", "password", "s3cret-pass", "role", "ADMIN"))
			.exchange()
			.expectStatus().isCreated()
			.expectBody()
			.jsonPath("$.tokenType").isEqualTo("Bearer")
			.jsonPath("$.token").isNotEmpty()
			.jsonPath("$.expiresAt").isEqualTo("2026-12-01T11:00:00Z")
			.jsonPath("$.user.id").isNumber()
			.jsonPath("$.user.name").isEqualTo("Asha")
			.jsonPath("$.user.email").isEqualTo("asha@example.com")
			.jsonPath("$.user.role").isEqualTo("USER")
			.jsonPath("$.user.password").doesNotExist()
			.jsonPath("$.user.passwordHash").doesNotExist();

		String storedHash = jdbc.sql("SELECT password_hash FROM users WHERE email = 'asha@example.com'")
			.query(String.class)
			.single();
		assertThat(storedHash).startsWith("$2").isNotEqualTo("s3cret-pass");
	}

	@Test
	void loginWithTheRightPasswordReturnsAToken() {
		register("asha@example.com", "s3cret-pass");

		http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", "asha@example.com", "password", "s3cret-pass"))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.token").isNotEmpty()
			.jsonPath("$.tokenType").isEqualTo("Bearer")
			.jsonPath("$.user.email").isEqualTo("asha@example.com")
			.jsonPath("$.user.role").isEqualTo("USER");
	}

	@Test
	void wrongPasswordAndUnknownEmailGetTheSame401InvalidCredentials() {
		register("asha@example.com", "s3cret-pass");

		String wrongPasswordDetail = loginExpecting401("asha@example.com", "wrong-pass");
		String unknownEmailDetail = loginExpecting401("nobody@example.com", "s3cret-pass");

		// Same message for both, so the API does not reveal which emails are registered.
		assertThat(wrongPasswordDetail).isNotBlank().isEqualTo(unknownEmailDetail);
	}

	private void register(String email, String password) {
		http.post().uri("/api/auth/register").contentType(APPLICATION_JSON)
			.body(Map.of("name", "Asha", "email", email, "password", password))
			.exchange()
			.expectStatus().isCreated();
	}

	private String loginExpecting401(String email, String password) {
		var problem = http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", email, "password", password))
			.exchange()
			.expectStatus().isUnauthorized()
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class)
			.returnResult()
			.getResponseBody();
		assertThat(problem).containsEntry("code", "INVALID_CREDENTIALS").containsEntry("status", 401);
		return (String) problem.get("detail");
	}

}
