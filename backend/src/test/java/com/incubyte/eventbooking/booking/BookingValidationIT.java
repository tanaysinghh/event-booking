package com.incubyte.eventbooking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

/** Invalid booking requests are rejected clearly and change nothing (B2, B3, E9). */
class BookingValidationIT extends ApiIT {

	private String admin;

	private String user;

	@BeforeEach
	void setUpPeople() {
		admin = adminToken();
		user = userToken("asha@example.com");
	}

	static Stream<Arguments> invalidTicketBodies() {
		return Stream.of(
				Arguments.of("{\"tickets\": 0}", "VALIDATION_FAILED"),
				Arguments.of("{\"tickets\": -1}", "VALIDATION_FAILED"),
				Arguments.of("{}", "VALIDATION_FAILED"),
				Arguments.of("{\"tickets\": 2.5}", "MALFORMED_REQUEST"),
				Arguments.of("{\"tickets\": \"2\"}", "MALFORMED_REQUEST"),
				Arguments.of("{\"tickets\": true}", "MALFORMED_REQUEST"));
	}

	@ParameterizedTest(name = "{0} -> {1}")
	@MethodSource("invalidTicketBodies")
	void anInvalidTicketCountIs400AndChangesNothing(String body, String expectedCode) {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 5);

		var problem = book(eventId, body).expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", expectedCode);
		assertNothingChanged(eventId, 5);
	}

	@Test
	void moreTicketsThanSeatsLeftIs409InsufficientSeatsAndChangesNothing() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 5);

		var problem = book(eventId, "{\"tickets\": 6}").expectStatus().isEqualTo(409)
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "INSUFFICIENT_SEATS");
		assertThat((String) problem.get("detail")).contains("5");
		assertNothingChanged(eventId, 5);
	}

	@Test
	void bookingExactlyTheSeatsLeftSucceedsAndLeavesNone() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 5);

		book(eventId, "{\"tickets\": 5}").expectStatus().isCreated();
		assertThat(seatsOf(eventId)).isZero();
	}

	@Test
	void aSoldOutEventIs409InsufficientSeats() {
		long eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 0);

		book(eventId, "{\"tickets\": 1}").expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("INSUFFICIENT_SEATS");
		assertNothingChanged(eventId, 0);
	}

	@Test
	void bookingAnEventThatDoesNotExistIs404EventNotFound() {
		book(999_999, "{\"tickets\": 1}").expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_NOT_FOUND");
	}

	private RestTestClient.ResponseSpec book(long eventId, String json) {
		return http.post().uri("/api/events/{id}/book", eventId).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.contentType(APPLICATION_JSON).body(json)
			.exchange();
	}

	private void assertNothingChanged(long eventId, int expectedSeats) {
		assertThat(seatsOf(eventId)).isEqualTo(expectedSeats);
		assertThat(jdbc.sql("SELECT count(*) FROM bookings").query(Integer.class).single()).isZero();
	}

}
