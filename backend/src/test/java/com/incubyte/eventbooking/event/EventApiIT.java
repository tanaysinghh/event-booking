package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

	@Test
	void listShowsOnlyUpcomingEventsSoonestFirst() {
		String admin = adminToken();
		createEvent(admin, "LATER", "2026-12-25T10:00:00Z");
		createEvent(admin, "PAST", "2026-12-02T10:00:00Z");
		createEvent(admin, "SOON", "2026-12-03T10:00:00Z");
		createEvent(admin, "NOW", "2026-12-04T10:00:00Z");
		// Move "now" so PAST has already happened and NOW starts exactly at this instant.
		clock.setTo(Instant.parse("2026-12-04T10:00:00Z"));
		String user = userToken("asha@example.com");

		http.get().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.items.length()").isEqualTo(1)
			.jsonPath("$.items[0].code").isEqualTo("LATER")
			.jsonPath("$.page").isEqualTo(0)
			.jsonPath("$.size").isEqualTo(20)
			.jsonPath("$.totalItems").isEqualTo(1)
			.jsonPath("$.totalPages").isEqualTo(1);
	}

	@Test
	void listSortsByStartTimeThenId() {
		String admin = adminToken();
		createEvent(admin, "CCC", "2026-12-20T10:00:00Z");
		createEvent(admin, "AAA", "2026-12-10T10:00:00Z");
		createEvent(admin, "BBB", "2026-12-20T10:00:00Z");

		http.get().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.items[*].code").isEqualTo(List.of("AAA", "CCC", "BBB"));
	}

	@Test
	void pagesSplitTheSortedListAndReportTheTotals() {
		String admin = adminToken();
		createEvent(admin, "FIRST", "2026-12-10T10:00:00Z");
		createEvent(admin, "SECOND", "2026-12-11T10:00:00Z");
		createEvent(admin, "THIRD", "2026-12-12T10:00:00Z");

		for (String path : List.of("/api/events?page=1&size=2", "/api/events/search?page=1&size=2")) {
			http.get().uri(path).header(HttpHeaders.AUTHORIZATION, bearer(admin))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.items[*].code").isEqualTo(List.of("THIRD"))
				.jsonPath("$.page").isEqualTo(1)
				.jsonPath("$.size").isEqualTo(2)
				.jsonPath("$.totalItems").isEqualTo(3)
				.jsonPath("$.totalPages").isEqualTo(2);
		}
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/api/events?size=101", "/api/events?size=0", "/api/events?page=-1",
			"/api/events/search?size=101", "/api/events/search?page=-1" })
	void outOfRangePagingIs400ValidationFailed(String path) {
		http.get().uri(path).header(HttpHeaders.AUTHORIZATION, bearer(userToken("asha@example.com")))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
	}

	private void createEvent(String adminToken, String code, String startsAt) {
		var body = new HashMap<>(coldplay());
		body.put("code", code);
		body.put("startsAt", startsAt);
		http.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
			.contentType(APPLICATION_JSON).body(body)
			.exchange()
			.expectStatus().isCreated();
	}

}
