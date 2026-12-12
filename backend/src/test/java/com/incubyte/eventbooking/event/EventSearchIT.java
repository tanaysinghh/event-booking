package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

/** Search filters are optional, combine with AND, and only ever return upcoming events (E5, E6). */
class EventSearchIT extends ApiIT {

	private String user;

	@BeforeEach
	void createCatalogue() {
		String admin = adminToken();
		create(admin, "COLDPLAY", "Coldplay Live", "DY Patil Stadium, Mumbai", "CONCERT", "2026-12-10T14:00:00Z", "1500.00");
		create(admin, "JAZZ", "Jazz Night", "Blue Frog, Mumbai", "CONCERT", "2026-12-12T15:00:00Z", "800.00");
		create(admin, "IPL", "IPL Final", "Wankhede, Mumbai", "SPORTS", "2026-12-15T14:00:00Z", "2500.00");
		create(admin, "HAMLET", "Hamlet", "Prithvi Theatre, Mumbai", "THEATRE", "2026-12-20T13:30:00Z", "600.00");
		create(admin, "PCT100", "100% Fun", "Bengaluru", "OTHER", "2026-12-22T10:00:00Z", "100.00");
		create(admin, "TENX", "1000 Fun", "Bengaluru", "OTHER", "2026-12-23T10:00:00Z", "100.00");
		create(admin, "OLDGIG", "Coldplay Warmup", "Pune", "CONCERT", "2026-12-02T14:00:00Z", "300.00");
		clock.setTo(Instant.parse("2026-12-05T00:00:00Z")); // OLDGIG is now in the past
		user = userToken("asha@example.com");
	}

	@Test
	void nameMatchesCaseInsensitivelyAnywhereInTheName() {
		assertThat(codesFor("name=cOLD")).containsExactly("COLDPLAY");
	}

	@Test
	void venueMatchesCaseInsensitivelyAnywhereInTheVenue() {
		assertThat(codesFor("venue=mumbai")).containsExactly("COLDPLAY", "JAZZ", "IPL", "HAMLET");
	}

	@Test
	void categoryMatchesExactlyIgnoringTheCaseOfTheInput() {
		assertThat(codesFor("category=sports")).containsExactly("IPL");
	}

	@Test
	void theDateRangeIsInclusiveAtBothEnds() {
		assertThat(codesFor("from=2026-12-12T15:00:00Z&to=2026-12-20T13:30:00Z")).containsExactly("JAZZ", "IPL", "HAMLET");
	}

	@Test
	void thePriceRangeIsInclusiveAtBothEnds() {
		assertThat(codesFor("minPrice=600&maxPrice=1500.00")).containsExactly("COLDPLAY", "JAZZ", "HAMLET");
	}

	@Test
	void allFiltersCombineWithAnd() {
		assertThat(codesFor("name=a&venue=mumbai&category=CONCERT&from=2026-12-11T00:00:00Z&to=2026-12-31T00:00:00Z"
				+ "&minPrice=500&maxPrice=1000")).containsExactly("JAZZ");
	}

	@Test
	void percentAndUnderscoreInTheNameAreMatchedLiterally() {
		assertThat(codesFor("name={name}", "100%")).containsExactly("PCT100");
		assertThat(codesFor("name={name}", "1_0")).isEmpty();
	}

	@Test
	void noFiltersReturnsEveryUpcomingEventLikeTheList() {
		assertThat(codesFor("")).containsExactly("COLDPLAY", "JAZZ", "IPL", "HAMLET", "PCT100", "TENX");
	}

	@Test
	void pastEventsAreNeverReturned() {
		assertThat(codesFor("name=coldplay")).containsExactly("COLDPLAY");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "from=2026-12-20T00:00:00Z&to=2026-12-10T00:00:00Z", "minPrice=900&maxPrice=100",
			"minPrice=-1", "maxPrice=-5", "category=PARTY", "from=2026-12-10T00:00:00", "minPrice=abc" })
	void invalidFiltersAre400ValidationFailed(String query) {
		http.get().uri("/api/events/search?" + query).header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
	}

	private List<String> codesFor(String query, Object... uriVariables) {
		@SuppressWarnings("unchecked")
		Map<String, Object> page = http.get().uri("/api/events/search?" + query, uriVariables)
			.header(HttpHeaders.AUTHORIZATION, bearer(user))
			.exchange()
			.expectStatus().isOk()
			.expectBody(Map.class).returnResult().getResponseBody();
		return ((List<?>) page.get("items")).stream().map(item -> (String) ((Map<?, ?>) item).get("code")).toList();
	}

	private void create(String admin, String code, String name, String venue, String category, String startsAt,
			String price) {
		http.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(admin)).contentType(APPLICATION_JSON)
			.body(Map.of("code", code, "name", name, "venue", venue, "category", category, "startsAt", startsAt,
					"ticketPrice", new BigDecimal(price), "seatsAvailable", 100))
			.exchange()
			.expectStatus().isCreated();
	}

}
