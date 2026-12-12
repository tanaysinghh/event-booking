package com.incubyte.eventbooking.common;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One injectable clock decides "now" everywhere, so tests can move time instead of waiting (D-08). */
@Configuration(proxyBeanMethods = false)
class ClockConfig {

	/** Ticks in whole microseconds, the precision PostgreSQL stores, so times read back equal times returned. */
	@Bean
	Clock clock() {
		return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
	}

}
