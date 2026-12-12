package com.incubyte.eventbooking.support;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoint that fails unexpectedly, to prove a 500 leaks nothing internal (X5). */
@RestController
class FailingTestController {

	@GetMapping("/api/test/unexpected-failure")
	String fail() {
		throw new IllegalStateException("internal detail: SELECT secret FROM vault");
	}

}
