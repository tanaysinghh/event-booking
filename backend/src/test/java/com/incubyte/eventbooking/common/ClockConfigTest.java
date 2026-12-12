package com.incubyte.eventbooking.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;

class ClockConfigTest {

	/**
	 * PostgreSQL keeps microseconds. If the clock were finer, a booking's bookedAt in the POST response would differ
	 * from the same booking read back later, so the application clock ticks in whole microseconds.
	 */
	@Test
	void theApplicationClockHasMicrosecondPrecisionLikeTheDatabase() {
		Clock clock = new ClockConfig().clock();

		for (int i = 0; i < 1_000; i++) {
			assertThat(clock.instant().getNano() % 1_000).isZero();
		}
	}

}
