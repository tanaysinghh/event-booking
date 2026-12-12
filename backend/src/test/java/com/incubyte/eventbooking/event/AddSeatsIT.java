package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

/** Admins add seats with a relative update, never past the 1,000,000 cap (E13, E14). */
class AddSeatsIT extends ApiIT {

	private String admin;

	@BeforeEach
	void logIn() {
		admin = adminToken();
	}

	@Test
	void addingFiftySeatsIncreasesTheCountByExactlyFifty() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 120);

		addSeats(eventId, "{\"seats\": 50}").expectStatus().isOk()
			.expectBody().jsonPath("$.id").isEqualTo(eventId).jsonPath("$.seatsAvailable").isEqualTo(170);
		assertThat(seatsOf(eventId)).isEqualTo(170);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "{\"seats\": 0}", "{\"seats\": -5}", "{\"seats\": 1000001}", "{\"seats\": 2.5}", "{}" })
	void anInvalidSeatCountIs400AndChangesNothing(String body) {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 120);

		addSeats(eventId, body).expectStatus().isBadRequest();
		assertThat(seatsOf(eventId)).isEqualTo(120);
	}

	@Test
	void goingPastTheCapCountingTicketsThatCouldStillBeCancelledIs409() {
		long eventId = createEvent(admin, "MEGAFEST", "2026-12-20T10:00:00Z", "10.00", 999_000);
		http.post().uri("/api/events/{id}/book", eventId).header(HttpHeaders.AUTHORIZATION, bearer(userToken("a@example.com")))
			.contentType(APPLICATION_JSON).body(Map.of("tickets", 1_000))
			.exchange().expectStatus().isCreated();

		// 998,000 left + 2,000 = 1,000,000, but the 1,000 booked tickets would come back on cancellation.
		addSeats(eventId, "{\"seats\": 2000}").expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("SEAT_LIMIT_EXCEEDED");
		assertThat(seatsOf(eventId)).isEqualTo(998_000);

		addSeats(eventId, "{\"seats\": 1000}").expectStatus().isOk();
	}

	@Test
	void aUserCannotAddSeats() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 120);

		http.post().uri("/api/events/{id}/add-seats", eventId)
			.header(HttpHeaders.AUTHORIZATION, bearer(userToken("a@example.com")))
			.contentType(APPLICATION_JSON).body("{\"seats\": 50}")
			.exchange()
			.expectStatus().isForbidden();
		assertThat(seatsOf(eventId)).isEqualTo(120);
	}

	@Test
	void addingSeatsToAnEventThatDoesNotExistIs404() {
		addSeats(999_999, "{\"seats\": 50}").expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_NOT_FOUND");
	}

	@Test
	void theDatabaseRefusesMoreThanAMillionSeats() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 120);

		assertThatThrownBy(() -> jdbc.sql("UPDATE events SET seats_available = 1000001 WHERE id = :id")
			.param("id", eventId).update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	private RestTestClient.ResponseSpec addSeats(long eventId, String json) {
		return http.post().uri("/api/events/{id}/add-seats", eventId).header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.contentType(APPLICATION_JSON).body(json)
			.exchange();
	}

}
