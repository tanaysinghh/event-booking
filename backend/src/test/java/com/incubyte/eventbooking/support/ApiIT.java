package com.incubyte.eventbooking.support;

import java.security.SecureRandom;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.incubyte.eventbooking.TestcontainersConfiguration;

/**
 * Base for HTTP integration tests: the real app on a random port, real PostgreSQL, a movable clock.
 * All subclasses share one Spring context and one container.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({ TestcontainersConfiguration.class, TestClockConfiguration.class })
public abstract class ApiIT {

	@Autowired
	protected RestTestClient http;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected JdbcClient jdbc;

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

}
