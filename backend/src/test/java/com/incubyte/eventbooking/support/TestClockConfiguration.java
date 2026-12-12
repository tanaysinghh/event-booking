package com.incubyte.eventbooking.support;

import java.time.Instant;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfiguration {

	/** Every test starts at this instant; tests move the clock explicitly when time matters. */
	public static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	@Bean
	@Primary
	MutableClock testClock() {
		return new MutableClock(NOW);
	}

}
