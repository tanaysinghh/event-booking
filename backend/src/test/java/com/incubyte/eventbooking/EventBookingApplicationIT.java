package com.incubyte.eventbooking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.incubyte.eventbooking.support.ApiIT;
import com.incubyte.eventbooking.support.TestClockConfiguration;

class EventBookingApplicationIT extends ApiIT {

	@Autowired
	private Clock injectedClock;

	@Test
	void contextLoadsAgainstRealPostgresWithTheTestClock() {
		assertThat(injectedClock.instant()).isEqualTo(TestClockConfiguration.NOW);
	}

}
