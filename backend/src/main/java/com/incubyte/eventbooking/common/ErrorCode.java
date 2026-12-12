package com.incubyte.eventbooking.common;

import org.springframework.http.HttpStatus;

/** Stable, machine-readable error codes (SPEC §5). A code never changes once published. */
public enum ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),
	/** Any other client error Spring MVC reports (e.g. a missing required header). */
	BAD_REQUEST(HttpStatus.BAD_REQUEST),
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
	EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT),
	FORBIDDEN(HttpStatus.FORBIDDEN),
	NOT_BOOKING_OWNER(HttpStatus.FORBIDDEN),
	EVENT_NOT_FOUND(HttpStatus.NOT_FOUND),
	BOOKING_NOT_FOUND(HttpStatus.NOT_FOUND),
	EVENT_CODE_TAKEN(HttpStatus.CONFLICT),
	INSUFFICIENT_SEATS(HttpStatus.CONFLICT),
	EVENT_ALREADY_STARTED(HttpStatus.CONFLICT),
	SEAT_LIMIT_EXCEEDED(HttpStatus.CONFLICT),
	EVENT_HAS_BOOKINGS(HttpStatus.CONFLICT),
	BOOKING_ALREADY_CANCELLED(HttpStatus.CONFLICT),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

}
