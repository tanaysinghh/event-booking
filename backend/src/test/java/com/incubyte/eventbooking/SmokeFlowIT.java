package com.incubyte.eventbooking;

import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

/** The walking skeleton end to end over HTTP: register, log in, admin creates, list, book. */
class SmokeFlowIT extends ApiIT {

	@Test
	void aNewUserCanFindAnEventAnAdminCreatedAndBookIt() {
		http.post().uri("/api/auth/register").contentType(APPLICATION_JSON)
			.body(Map.of("name", "Asha", "email", "asha@example.com", "password", "s3cret-pass"))
			.exchange()
			.expectStatus().isCreated();
		String user = loginToken("asha@example.com", "s3cret-pass");

		long eventId = createEvent(adminToken(), "TECHCONF", "2026-12-15T04:30:00Z", "2500.00", 50);

		http.get().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.items[0].id").isEqualTo(eventId)
			.jsonPath("$.items[0].seatsAvailable").isEqualTo(50);

		http.post().uri("/api/events/{id}/book", eventId).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.contentType(APPLICATION_JSON).body(Map.of("tickets", 4))
			.exchange()
			.expectStatus().isCreated()
			.expectBody()
			.jsonPath("$.totalPrice").isEqualTo(10000.0);

		http.get().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.items[0].seatsAvailable").isEqualTo(46);
	}

	private String loginToken(String email, String password) {
		@SuppressWarnings("unchecked")
		Map<String, Object> body = http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", email, "password", password))
			.exchange()
			.expectStatus().isOk()
			.expectBody(Map.class).returnResult().getResponseBody();
		return (String) body.get("token");
	}

}
