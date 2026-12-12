package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.support.ApiIT;

/** Deleting is a soft delete, refused while confirmed bookings exist (E9, E11, E12, E3). */
class EventDeleteIT extends ApiIT {

	private String admin;

	private String user;

	private long eventId;

	@BeforeEach
	void createEventToDelete() {
		admin = adminToken();
		user = userToken("asha@example.com");
		eventId = createEvent(admin, "TECHCONF", "2026-12-20T10:00:00Z", "999.00", 100);
	}

	@Test
	void deletingAnEventWithoutBookingsIs204AndHidesItEverywhere() {
		delete(eventId).expectStatus().isNoContent();

		assertThat(listedCodes("/api/events")).isEmpty();
		assertThat(listedCodes("/api/events/search?name=tech")).isEmpty();
		assertThat(jdbc.sql("SELECT deleted_at IS NOT NULL FROM events WHERE id = :id").param("id", eventId)
			.query(Boolean.class).single()).as("row kept, marked deleted").isTrue();
	}

	@Test
	void aDeletedEventBehavesAsNotFound() {
		delete(eventId).expectStatus().isNoContent();

		expectEventNotFound(delete(eventId));
		expectEventNotFound(as(admin, http.put().uri("/api/events/{id}", eventId)).body(Map.of("code", "TECHCONF",
				"name", "n", "venue", "v", "category", "OTHER", "startsAt", "2026-12-21T10:00:00Z", "ticketPrice",
				new BigDecimal("1.00"))).exchange());
		expectEventNotFound(as(admin, http.post().uri("/api/events/{id}/add-seats", eventId))
			.body(Map.of("seats", 5)).exchange());
		expectEventNotFound(as(user, http.post().uri("/api/events/{id}/book", eventId))
			.body(Map.of("tickets", 1)).exchange());
	}

	@Test
	void anEventWithOnlyCancelledBookingsCanBeDeleted() {
		book(2);
		jdbc.sql("UPDATE bookings SET status = 'CANCELLED', cancelled_at = now()").update();

		delete(eventId).expectStatus().isNoContent();
		assertThat(jdbc.sql("SELECT count(*) FROM bookings").query(Integer.class).single()).as("history kept").isEqualTo(1);
	}

	@Test
	void theCodeOfADeletedEventCanBeUsedAgain() {
		delete(eventId).expectStatus().isNoContent();

		createEvent(admin, "TECHCONF", "2026-12-24T10:00:00Z", "999.00", 100);
		assertThat(listedCodes("/api/events")).containsExactly("TECHCONF");
	}

	@Test
	void anEventWithAConfirmedBookingCannotBeDeleted() {
		book(2);

		delete(eventId).expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("EVENT_HAS_BOOKINGS");
		assertThat(listedCodes("/api/events")).containsExactly("TECHCONF");
	}

	@Test
	void aUserCannotDeleteAnEvent() {
		http.delete().uri("/api/events/{id}", eventId).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isForbidden();
		assertThat(listedCodes("/api/events")).containsExactly("TECHCONF");
	}

	@Test
	void deletingAnEventThatDoesNotExistIs404() {
		expectEventNotFound(delete(999_999));
	}

	private void book(int tickets) {
		as(user, http.post().uri("/api/events/{id}/book", eventId)).body(Map.of("tickets", tickets))
			.exchange().expectStatus().isCreated();
	}

	private RestTestClient.ResponseSpec delete(long id) {
		return http.delete().uri("/api/events/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(admin)).exchange();
	}

	private static RestTestClient.RequestBodySpec as(String token, RestTestClient.RequestBodySpec request) {
		return request.header(HttpHeaders.AUTHORIZATION, bearer(token)).contentType(APPLICATION_JSON);
	}

	private static void expectEventNotFound(RestTestClient.ResponseSpec response) {
		response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("EVENT_NOT_FOUND");
	}

	private List<String> listedCodes(String path) {
		@SuppressWarnings("unchecked")
		Map<String, Object> page = http.get().uri(path).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange().expectStatus().isOk()
			.expectBody(Map.class).returnResult().getResponseBody();
		return ((List<?>) page.get("items")).stream().map(item -> (String) ((Map<?, ?>) item).get("code")).toList();
	}

}
