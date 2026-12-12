package com.incubyte.eventbooking.common;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Renders every error as RFC 9457 Problem Details with a stable {@code code} member (D-10). */
@RestControllerAdvice
class ApiExceptionHandler {

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ProblemDetail> handleApiException(ApiException e) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(e.code().status(), e.getMessage());
		problem.setProperty("code", e.code().name());
		return ResponseEntity.status(e.code().status()).body(problem);
	}

}
