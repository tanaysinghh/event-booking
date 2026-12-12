package com.incubyte.eventbooking.support;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.TestcontainersConfiguration;
import com.incubyte.eventbooking.auth.Role;
import com.incubyte.eventbooking.auth.UserRepository;

/**
 * Base for HTTP integration tests: the real app on a random port, real PostgreSQL, a movable clock.
 * All subclasses share one Spring context and one container.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({ TestcontainersConfiguration.class, TestClockConfiguration.class, FailingTestController.class })
public abstract class ApiIT {

	@Autowired
	protected RestTestClient http;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected JdbcClient jdbc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	// A fresh random secret per test run, so no signing key is ever committed.
	@DynamicPropertySource
	static void secrets(DynamicPropertyRegistry registry) {
		byte[] bytes = new byte[48];
		new SecureRandom().nextBytes(bytes);
		registry.add("app.jwt.secret", () -> Base64.getEncoder().encodeToString(bytes));
	}

	@BeforeEach
	void resetState() {
		clock.setTo(TestClockConfiguration.NOW);
		// Every test starts from empty tables; Flyway's history stays so migrations don't re-run.
		jdbc.sql("""
				DO $$ DECLARE t text; BEGIN
				  FOR t IN SELECT tablename FROM pg_tables
				           WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history' LOOP
				    EXECUTE 'TRUNCATE TABLE ' || quote_ident(t) || ' RESTART IDENTITY CASCADE';
				  END LOOP;
				END $$""").update();
	}

	/** Registers a USER through the API and returns their bearer token. */
	protected String userToken(String email) {
		return tokenFrom(http.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("name", "User", "email", email, "password", "user-pass-123"))
			.exchange()
			.expectStatus().isCreated());
	}

	/** Admins cannot register, so the test inserts one directly and logs in through the API. */
	protected String adminToken() {
		users.insert("Admin", "admin@example.com", passwordEncoder.encode("admin-pass-123"), Role.ADMIN, clock.instant());
		return tokenFrom(http.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("email", "admin@example.com", "password", "admin-pass-123"))
			.exchange()
			.expectStatus().isOk());
	}

	/** Creates an event through the admin API and returns its id. */
	protected long createEvent(String adminToken, String code, String startsAt, String price, int seats) {
		Map<String, Object> body = Map.of("code", code, "name", "Event " + code, "venue", "Venue " + code,
				"category", "CONCERT", "startsAt", startsAt, "ticketPrice", new BigDecimal(price),
				"seatsAvailable", seats);
		@SuppressWarnings("unchecked")
		Map<String, Object> created = http.post().uri("/api/events")
			.header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
			.contentType(MediaType.APPLICATION_JSON).body(body)
			.exchange()
			.expectStatus().isCreated()
			.expectBody(Map.class).returnResult().getResponseBody();
		return ((Number) created.get("id")).longValue();
	}

	protected int seatsOf(long eventId) {
		return jdbc.sql("SELECT seats_available FROM events WHERE id = :id").param("id", eventId)
			.query(Integer.class).single();
	}

	private static String tokenFrom(RestTestClient.ResponseSpec response) {
		@SuppressWarnings("unchecked")
		Map<String, Object> body = response.expectBody(Map.class).returnResult().getResponseBody();
		return (String) body.get("token");
	}

	protected static String bearer(String token) {
		return "Bearer " + token;
	}

}
