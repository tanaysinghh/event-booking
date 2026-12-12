package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

/** PUT replaces an event's details but never its seats (E7, E8, E9, E10). */
class EventUpdateIT extends ApiIT {

	private String admin;

	private long eventId;

	@BeforeEach
	void createEventToEdit() {
		admin = adminToken();
		eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 300);
	}

	static Map<String, Object> edit(String code, String startsAt) {
		return new HashMap<>(Map.of("code", code, "name", "Tech Conf 2026", "venue", "KTPO, Bengaluru", "category",
				"CONFERENCE", "startsAt", startsAt, "ticketPrice", new BigDecimal("1299.00")));
	}

	@Test
	void anAdminReplacesTheDetailsAndSeatsInTheBodyAreIgnored() {
		Map<String, Object> body = edit("TECHCONF-26", "2026-12-21T04:30:00Z");
		body.put("seatsAvailable", 5);

		put(eventId, body).expectStatus().isOk()
			.expectBody()
			.jsonPath("$.id").isEqualTo(eventId)
			.jsonPath("$.code").isEqualTo("TECHCONF-26")
			.jsonPath("$.name").isEqualTo("Tech Conf 2026")
			.jsonPath("$.venue").isEqualTo("KTPO, Bengaluru")
			.jsonPath("$.category").isEqualTo("CONFERENCE")
			.jsonPath("$.startsAt").isEqualTo("2026-12-21T04:30:00Z")
			.jsonPath("$.ticketPrice").isEqualTo(1299.0)
			.jsonPath("$.seatsAvailable").isEqualTo(300);
		assertThat(seatsOf(eventId)).isEqualTo(300);
	}

	@Test
	void keepingTheEventsOwnCodeIsAllowed() {
		put(eventId, edit("TECHCONF", "2026-12-20T10:00:00Z")).expectStatus().isOk();
	}

	@Test
	void takingAnotherEventsCodeIs409EventCodeTaken() {
		createEvent(admin, "OTHER-EVT", "2026-12-22T10:00:00Z", "100.00", 10);

		put(eventId, edit("other-evt", "2026-12-20T10:00:00Z")).expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_CODE_TAKEN");
		assertThat(jdbc.sql("SELECT code FROM events WHERE id = :id").param("id", eventId).query(String.class).single())
			.isEqualTo("TECHCONF");
	}

	@Test
	void updatingAnEventThatDoesNotExistIs404EventNotFound() {
		put(999_999, edit("TECHCONF", "2026-12-20T10:00:00Z")).expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_NOT_FOUND");
	}

	@Test
	void aUserCannotUpdateAnEvent() {
		http.put().uri("/api/events/{id}", eventId).header(HttpHeaders.AUTHORIZATION, bearer(userToken("a@example.com")))
			.contentType(APPLICATION_JSON).body(edit("TECHCONF", "2026-12-20T10:00:00Z"))
			.exchange()
			.expectStatus().isForbidden();
	}

	@Test
	void changingThePriceDoesNotChangeExistingBookings() {
		String user = userToken("asha@example.com");
		http.post().uri("/api/events/{id}/book", eventId).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.contentType(APPLICATION_JSON).body(Map.of("tickets", 2))
			.exchange().expectStatus().isCreated();

		put(eventId, edit("TECHCONF", "2026-12-20T10:00:00Z")).expectStatus().isOk();

		var booking = jdbc.sql("SELECT unit_price, total_price FROM bookings").query().singleRow();
		assertThat((BigDecimal) booking.get("unit_price")).isEqualByComparingTo("999.00");
		assertThat((BigDecimal) booking.get("total_price")).isEqualByComparingTo("1998.00");
	}

	@Test
	void aStartedEventCanBeEditedIfItsStartIsUnchanged() {
		clock.setTo(Instant.parse("2026-12-20T11:00:00Z")); // the event started an hour ago
		admin = adminTokenAgain();

		put(eventId, edit("TECHCONF", "2026-12-20T10:00:00Z")).expectStatus().isOk();
	}

	@Test
	void movingAStartedEventToAnotherPastTimeIs400() {
		clock.setTo(Instant.parse("2026-12-20T11:00:00Z"));
		admin = adminTokenAgain();

		put(eventId, edit("TECHCONF", "2026-12-20T09:00:00Z")).expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo("startsAt");
	}

	@Test
	void aStartedEventCanBeMovedIntoTheFuture() {
		clock.setTo(Instant.parse("2026-12-20T11:00:00Z"));
		admin = adminTokenAgain();

		put(eventId, edit("TECHCONF", "2026-12-27T10:00:00Z")).expectStatus().isOk();
	}

	/** The first token was issued before the clock moved, so it has expired; log in again. */
	private String adminTokenAgain() {
		@SuppressWarnings("unchecked")
		Map<String, Object> body = http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", "admin@example.com", "password", "admin-pass-123"))
			.exchange().expectStatus().isOk()
			.expectBody(Map.class).returnResult().getResponseBody();
		return (String) body.get("token");
	}

	private RestTestClient.ResponseSpec put(long id, Map<String, Object> body) {
		return http.put().uri("/api/events/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.contentType(APPLICATION_JSON).body(body)
			.exchange();
	}

}
