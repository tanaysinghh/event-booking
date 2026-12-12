package com.incubyte.eventbooking.common;

/** A business-rule failure the client can act on; rendered as Problem Details with its code. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	public ApiException(ErrorCode code, String detail) {
		super(detail);
		this.code = code;
	}

	public ErrorCode code() {
		return code;
	}

	/** The request field this error is about, or null when it is not about one field. */
	public String field() {
		return null;
	}

}
