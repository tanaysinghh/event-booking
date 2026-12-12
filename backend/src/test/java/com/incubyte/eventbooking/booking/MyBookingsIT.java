package com.incubyte.eventbooking.booking;

import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

/** Each user sees only their own bookings, including cancelled ones and those for deleted events (B8, E11). */
class MyBookingsIT extends ApiIT {

	@Test
	void aUserSeesOnlyTheirOwnBookingsNewestFirstWithAnEventSummary() {
		String admin = adminToken();
		long concert = createEvent(admin, "CONCERT", "2026-12-20T14:00:00Z", "1500.00", 100);
		long play = createEvent(admin, "PLAY", "2026-12-22T14:00:00Z", "600.00", 100);
		String asha = userToken("asha@example.com");
		String ravi = userToken("ravi@example.com");

		book(asha, concert, 2);
		clock.advance(Duration.ofMinutes(5));
		book(ravi, concert, 1);
		clock.advance(Duration.ofMinutes(5));
		book(asha, play, 3);

		http.get().uri("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, bearer(asha))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.length()").isEqualTo(2)
			.jsonPath("$[0].event.code").isEqualTo("PLAY")
			.jsonPath("$[0].tickets").isEqualTo(3)
			.jsonPath("$[0].totalPrice").isEqualTo(1800.0)
			.jsonPath("$[0].bookedAt").isEqualTo("2026-12-01T10:10:00Z")
			.jsonPath("$[0].event.name").isEqualTo("Event PLAY")
			.jsonPath("$[0].event.venue").isEqualTo("Venue PLAY")
			.jsonPath("$[0].event.startsAt").isEqualTo("2026-12-22T14:00:00Z")
			.jsonPath("$[1].event.code").isEqualTo("CONCERT")
			.jsonPath("$[1].tickets").isEqualTo(2);
	}

	@Test
	void cancelledBookingsStayVisibleEvenAfterTheirEventIsDeleted() {
		String admin = adminToken();
		long eventId = createEvent(admin, "GONE", "2026-12-20T14:00:00Z", "100.00", 10);
		String asha = userToken("asha@example.com");
		book(asha, eventId, 1);
		jdbc.sql("UPDATE bookings SET status = 'CANCELLED', cancelled_at = now()").update();
		http.delete().uri("/api/events/{id}", eventId).header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.exchange().expectStatus().isNoContent();

		http.get().uri("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, bearer(asha))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$[*].event.code").isEqualTo(List.of("GONE"))
			.jsonPath("$[0].status").isEqualTo("CANCELLED")
			.jsonPath("$[0].cancelledAt").isNotEmpty();
	}

	@Test
	void aUserWithoutBookingsGetsAnEmptyList() {
		http.get().uri("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, bearer(userToken("asha@example.com")))
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.length()").isEqualTo(0);
	}

	private void book(String token, long eventId, int tickets) {
		http.post().uri("/api/events/{id}/book", eventId).header(HttpHeaders.AUTHORIZATION, bearer(token))
			.contentType(APPLICATION_JSON).body(Map.of("tickets", tickets))
			.exchange().expectStatus().isCreated();
	}

}
