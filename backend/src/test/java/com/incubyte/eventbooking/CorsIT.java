package com.incubyte.eventbooking;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

/** Browsers may call the API only from the configured frontend origins (X6). */
class CorsIT extends ApiIT {

	@Test
	void aPreflightFromTheFrontendOriginIsAllowed() {
		http.options().uri("/api/events")
			.header(HttpHeaders.ORIGIN, "http://localhost:5173")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
	}

	@Test
	void aPreflightFromAnyOtherOriginIsRefused() {
		http.options().uri("/api/events")
			.header(HttpHeaders.ORIGIN, "http://evil.test")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
			.exchange()
			.expectStatus().isForbidden()
			.expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
	}

}
