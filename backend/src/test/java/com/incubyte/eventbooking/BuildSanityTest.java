package com.incubyte.eventbooking;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BuildSanityTest {

	@Test
	void runsOnJava21() {
		assertThat(Runtime.version().feature()).isEqualTo(21);
	}

}
