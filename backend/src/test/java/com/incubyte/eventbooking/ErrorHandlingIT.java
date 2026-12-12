package com.incubyte.eventbooking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.incubyte.eventbooking.support.ApiIT;

/** Every failure, including framework-level ones, uses the same Problem Details shape (X1, X2, X5, X9). */
class ErrorHandlingIT extends ApiIT {

	private String token;

	@BeforeEach
	void logIn() {
		token = userToken("asha@example.com");
	}

	@Test
	void malformedJsonIs400MalformedRequest() {
		var problem = http.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.body("{\"email\": \"asha@example.com\", ")
			.exchange()
			.expectStatus().isBadRequest()
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "MALFORMED_REQUEST").containsEntry("status", 400);
	}

	@Test
	void aNonNumericPathIdIs400ValidationFailed() {
		var problem = http.post().uri("/api/events/abc/book").header(HttpHeaders.AUTHORIZATION, bearer(token))
			.contentType(MediaType.APPLICATION_JSON).body(Map.of("tickets", 1))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "VALIDATION_FAILED");
	}

	@Test
	void anUnknownRouteIs404NotFound() {
		var problem = http.get().uri("/api/no-such-thing").header(HttpHeaders.AUTHORIZATION, bearer(token))
			.exchange()
			.expectStatus().isNotFound()
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "NOT_FOUND");
	}

	@Test
	void aWrongMethodOnAKnownPathIs405MethodNotAllowed() {
		var problem = http.delete().uri("/api/auth/login").header(HttpHeaders.AUTHORIZATION, bearer(token))
			.exchange()
			.expectStatus().isEqualTo(405)
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "METHOD_NOT_ALLOWED");
	}

	@Test
	void aNonJsonBodyIs415UnsupportedMediaType() {
		var problem = http.post().uri("/api/auth/login").contentType(MediaType.TEXT_PLAIN)
			.body("email=asha@example.com")
			.exchange()
			.expectStatus().isEqualTo(415)
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "UNSUPPORTED_MEDIA_TYPE");
	}

	@Test
	void anUnexpectedFailureIs500WithoutInternalDetails() {
		String body = new String(http.get().uri("/api/test/unexpected-failure")
			.header(HttpHeaders.AUTHORIZATION, bearer(token))
			.exchange()
			.expectStatus().isEqualTo(500)
			.expectHeader().contentType("application/problem+json")
			.expectBody().returnResult().getResponseBodyContent());

		assertThat(body).contains("\"code\":\"INTERNAL_ERROR\"")
			.doesNotContain("SELECT", "secret", "IllegalStateException", "at com.");
	}

}
