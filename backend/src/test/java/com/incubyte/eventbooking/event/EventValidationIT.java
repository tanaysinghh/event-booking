package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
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

class EventValidationIT extends ApiIT {

	private String admin;

	@BeforeEach
	void logInAsAdmin() {
		admin = adminToken();
	}

	static Map<String, Object> validEvent() {
		return new HashMap<>(Map.of("code", "TECHCONF-26", "name", "Tech Conf", "venue", "Bengaluru",
				"category", "CONFERENCE", "startsAt", "2026-12-20T10:00:00+05:30", "ticketPrice",
				new BigDecimal("999.00"), "seatsAvailable", 300));
	}

	static Stream<Arguments> invalidFields() {
		return Stream.of(
				Arguments.of("code", "AB"),
				Arguments.of("code", "X".repeat(21)),
				Arguments.of("code", "BAD CODE!"),
				Arguments.of("name", " "),
				Arguments.of("name", "n".repeat(121)),
				Arguments.of("venue", ""),
				Arguments.of("category", "PARTY"),
				Arguments.of("startsAt", "2026-11-30T10:00:00Z"), // before the test clock's now
				Arguments.of("ticketPrice", new BigDecimal("-1")),
				Arguments.of("ticketPrice", new BigDecimal("1000000.01")),
				Arguments.of("ticketPrice", new BigDecimal("10.125")),
				Arguments.of("seatsAvailable", -1),
				Arguments.of("seatsAvailable", 1_000_001));
	}

	@ParameterizedTest(name = "{0} = {1}")
	@MethodSource("invalidFields")
	void anInvalidFieldIs400ValidationFailedNamingThatField(String field, Object value) {
		Map<String, Object> body = validEvent();
		body.put(field, value);

		var problem = create(body).expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "VALIDATION_FAILED");
		assertThat(fieldsIn(problem)).containsExactly(field);
		assertThat(eventCount()).isZero();
	}

	@Test
	void aStartTimeWithoutAnOffsetIs400MalformedRequestNamingTheField() {
		Map<String, Object> body = validEvent();
		body.put("startsAt", "2026-12-20T10:00:00");

		var problem = create(body).expectStatus().isBadRequest()
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "MALFORMED_REQUEST");
		assertThat(fieldsIn(problem)).containsExactly("startsAt");
	}

	@Test
	void theCodeIsTrimmedAndUpperCasedAndTheCategoryIsCaseInsensitive() {
		Map<String, Object> body = validEvent();
		body.put("code", "  techconf-26 ");
		body.put("category", "conference");

		create(body).expectStatus().isCreated()
			.expectBody()
			.jsonPath("$.code").isEqualTo("TECHCONF-26")
			.jsonPath("$.category").isEqualTo("CONFERENCE");
	}

	@Test
	void aCodeAlreadyInUseIs409EventCodeTakenRegardlessOfCase() {
		create(validEvent()).expectStatus().isCreated();
		Map<String, Object> sameCode = validEvent();
		sameCode.put("code", "techconf-26");

		var problem = create(sameCode).expectStatus().isEqualTo(409)
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "EVENT_CODE_TAKEN");
		assertThat(eventCount()).isEqualTo(1);
	}

	private RestTestClient.ResponseSpec create(Map<String, Object> body) {
		return http.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(admin))
			.contentType(APPLICATION_JSON).body(body)
			.exchange();
	}

	private int eventCount() {
		return jdbc.sql("SELECT count(*) FROM events").query(Integer.class).single();
	}

	private static List<String> fieldsIn(Map<?, ?> problem) {
		return ((List<?>) problem.get("errors")).stream().map(error -> (String) ((Map<?, ?>) error).get("field")).toList();
	}

}
