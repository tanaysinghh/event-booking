package com.incubyte.eventbooking.common;

import org.springframework.http.HttpStatus;

/** Stable, machine-readable error codes (SPEC §5). A code never changes once published. */
public enum ErrorCode {

	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

}
