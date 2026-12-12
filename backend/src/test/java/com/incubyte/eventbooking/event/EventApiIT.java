package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

class EventApiIT extends ApiIT {

	private static Map<String, Object> coldplay() {
		return Map.of("code", "COLDPLAY-MUM-26", "name", "Coldplay Live", "venue", "DY Patil Stadium, Mumbai",
				"category", "CONCERT", "startsAt", "2026-12-20T19:30:00+05:30", "ticketPrice", new BigDecimal("1499.50"),
				"seatsAvailable", 120);
	}

	@Test
	void adminCreatesAnEventAndGets201WithItsLocation() {
		String admin = adminToken();

		var result = http.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.contentType(APPLICATION_JSON).body(coldplay())
			.exchange()
			.expectStatus().isCreated()
			.expectBody()
			.jsonPath("$.id").isNumber()
			.jsonPath("$.code").isEqualTo("COLDPLAY-MUM-26")
			.jsonPath("$.name").isEqualTo("Coldplay Live")
			.jsonPath("$.venue").isEqualTo("DY Patil Stadium, Mumbai")
			.jsonPath("$.category").isEqualTo("CONCERT")
			.jsonPath("$.startsAt").isEqualTo("2026-12-20T14:00:00Z") // stored and returned in UTC
			.jsonPath("$.seatsAvailable").isEqualTo(120)
			.returnResult();

		long id = jdbc.sql("SELECT id FROM events WHERE code = 'COLDPLAY-MUM-26'").query(Long.class).single();
		assertThat(result.getResponseHeaders().getLocation()).hasPath("/api/events/" + id);
		// Money stays an exact decimal end to end: no 1499.5 rounding through a double.
		assertThat(new String(result.getResponseBodyContent())).contains("\"ticketPrice\":1499.50");
		assertThat(jdbc.sql("SELECT ticket_price FROM events WHERE id = :id").param("id", id)
			.query(BigDecimal.class).single()).isEqualByComparingTo("1499.50");
	}

}
