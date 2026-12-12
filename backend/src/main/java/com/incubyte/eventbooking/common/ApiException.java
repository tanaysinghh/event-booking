package com.incubyte.eventbooking.common;

/** A business-rule failure the client can act on; rendered as Problem Details with its code. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	private final String field;

	public ApiException(ErrorCode code, String detail) {
		this(code, detail, null);
	}

	/** For a rule about one request field, so the client can show the message next to that field. */
	public ApiException(ErrorCode code, String detail, String field) {
		super(detail);
		this.code = code;
		this.field = field;
	}

	public ErrorCode code() {
		return code;
	}

	/** The request field this error is about, or null when it is not about one field. */
	public String field() {
		return field;
	}

}
