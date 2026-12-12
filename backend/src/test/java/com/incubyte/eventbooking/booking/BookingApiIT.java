package com.incubyte.eventbooking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

class BookingApiIT extends ApiIT {

	@Test
	void aUserBooksTwoTicketsAndTheSeatsDecreaseByTwo() {
		long eventId = createEvent(adminToken(), "COLDPLAY", "2026-12-20T14:00:00Z", "1499.50", 120);
		String user = userToken("asha@example.com");

		var result = http.post().uri("/api/events/{id}/book", eventId)
			.header(HttpHeaders.AUTHORIZATION, bearer(user))
			.contentType(APPLICATION_JSON).body(Map.of("tickets", 2))
			.exchange()
			.expectStatus().isCreated()
			.expectBody()
			.jsonPath("$.id").isNumber()
			.jsonPath("$.tickets").isEqualTo(2)
			.jsonPath("$.status").isEqualTo("CONFIRMED")
			.jsonPath("$.bookedAt").isEqualTo("2026-12-01T10:00:00Z")
			.jsonPath("$.cancelledAt").isEmpty()
			.jsonPath("$.event.id").isEqualTo(eventId)
			.jsonPath("$.event.code").isEqualTo("COLDPLAY")
			.jsonPath("$.event.startsAt").isEqualTo("2026-12-20T14:00:00Z")
			.returnResult();

		String json = new String(result.getResponseBodyContent());
		assertThat(json).contains("\"unitPrice\":1499.50").contains("\"totalPrice\":2999.00");
		assertThat(seatsOf(eventId)).isEqualTo(118);

		var stored = jdbc.sql("""
				SELECT b.tickets, b.unit_price, b.total_price, b.status, u.email
				FROM bookings b JOIN users u ON u.id = b.user_id
				WHERE b.event_id = :eventId""")
			.param("eventId", eventId)
			.query()
			.singleRow();
		assertThat(stored).containsEntry("tickets", 2).containsEntry("status", "CONFIRMED")
			.containsEntry("email", "asha@example.com");
		assertThat((BigDecimal) stored.get("total_price")).isEqualByComparingTo("2999.00");
		assertThat((BigDecimal) stored.get("unit_price")).isEqualByComparingTo("1499.50");
	}

}
