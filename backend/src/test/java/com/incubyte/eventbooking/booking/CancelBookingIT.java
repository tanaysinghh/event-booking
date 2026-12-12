package com.incubyte.eventbooking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

/** Only the owner cancels, only once, and only before the event starts (B9-B12, B14). */
class CancelBookingIT extends ApiIT {

	private String admin;

	private String asha;

	private long eventId;

	private long bookingId;

	@BeforeEach
	void ashaBooksThreeTickets() {
		admin = adminToken();
		eventId = createEvent(admin, "COLDPLAY", "2026-12-20T14:00:00Z", "1500.00", 100);
		asha = userToken("asha@example.com");
		@SuppressWarnings("unchecked")
		Map<String, Object> booking = http.post().uri("/api/events/{id}/book", eventId)
			.header(HttpHeaders.AUTHORIZATION, bearer(asha)).contentType(APPLICATION_JSON).body(Map.of("tickets", 3))
			.exchange().expectStatus().isCreated()
			.expectBody(Map.class).returnResult().getResponseBody();
		bookingId = ((Number) booking.get("id")).longValue();
	}

	@Test
	void theOwnerCancelsAndTheSeatsComeBack() {
		clock.advance(Duration.ofMinutes(30));

		cancel(asha, bookingId).expectStatus().isOk()
			.expectBody()
			.jsonPath("$.id").isEqualTo(bookingId)
			.jsonPath("$.status").isEqualTo("CANCELLED")
			.jsonPath("$.cancelledAt").isEqualTo("2026-12-01T10:30:00Z")
			.jsonPath("$.tickets").isEqualTo(3);

		assertThat(seatsOf(eventId)).isEqualTo(100);
		assertThat(status()).isEqualTo("CANCELLED");
	}

	@Test
	void anotherUserCannotCancelSomeoneElsesBooking() {
		cancel(userToken("ravi@example.com"), bookingId).expectStatus().isForbidden()
			.expectBody().jsonPath("$.code").isEqualTo("NOT_BOOKING_OWNER");
		assertUnchanged();
	}

	@Test
	void evenAnAdminCannotCancelSomeoneElsesBooking() {
		cancel(admin, bookingId).expectStatus().isForbidden()
			.expectBody().jsonPath("$.code").isEqualTo("NOT_BOOKING_OWNER");
		assertUnchanged();
	}

	@Test
	void aBookingCannotBeCancelledTwice() {
		cancel(asha, bookingId).expectStatus().isOk();

		cancel(asha, bookingId).expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("BOOKING_ALREADY_CANCELLED");
		assertThat(seatsOf(eventId)).as("seats returned once only").isEqualTo(100);
	}

	@Test
	void aBookingCannotBeCancelledOnceTheEventHasStarted() {
		clock.setTo(Instant.parse("2026-12-20T14:00:00Z"));
		String freshToken = login("asha@example.com", "user-pass-123"); // the old token expired with the clock move

		cancel(freshToken, bookingId).expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_ALREADY_STARTED");
		assertUnchanged();
	}

	@Test
	void cancellingABookingThatDoesNotExistIs404() {
		cancel(asha, 999_999).expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("BOOKING_NOT_FOUND");
	}

	private RestTestClient.ResponseSpec cancel(String token, long id) {
		return http.post().uri("/api/bookings/{id}/cancel", id).header(HttpHeaders.AUTHORIZATION, bearer(token))
			.exchange();
	}

	private String login(String email, String password) {
		@SuppressWarnings("unchecked")
		Map<String, Object> body = http.post().uri("/api/auth/login").contentType(APPLICATION_JSON)
			.body(Map.of("email", email, "password", password))
			.exchange().expectStatus().isOk()
			.expectBody(Map.class).returnResult().getResponseBody();
		return (String) body.get("token");
	}

	private String status() {
		return jdbc.sql("SELECT status FROM bookings WHERE id = :id").param("id", bookingId).query(String.class).single();
	}

	private void assertUnchanged() {
		assertThat(status()).isEqualTo("CONFIRMED");
		assertThat(seatsOf(eventId)).isEqualTo(97);
	}

}
