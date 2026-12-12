package com.incubyte.eventbooking.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import tools.jackson.core.JacksonException;

/**
 * Renders every error as RFC 9457 Problem Details with a stable {@code code} member (D-10). Spring MVC's own
 * exceptions are handled by the base class; this class only adds the code, so the shape is the same everywhere.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ProblemDetail> handleApiException(ApiException e) {
		ResponseEntity<ProblemDetail> response = problem(e.code(), e.getMessage());
		if (e.field() != null) {
			response.getBody().setProperty("errors", List.of(Map.of("field", e.field(), "message", e.getMessage())));
		}
		return response;
	}

	/** Anything unexpected: log it in full, but tell the client nothing about internals (X5). */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
		log.error("Unexpected failure", e);
		return problem(ErrorCode.INTERNAL_ERROR, "Something went wrong on our side.");
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ResponseEntity<Object> response = super.handleExceptionInternal(e, body, headers, status, request);
		if (response != null && response.getBody() instanceof ProblemDetail problem) {
			problem.setProperty("code", codeFor(e, status).name());
			if (e instanceof MethodArgumentNotValidException invalid) {
				problem.setProperty("errors", fieldErrors(invalid));
			}
			else if (e instanceof HttpMessageNotReadableException unreadable && fieldOf(unreadable) != null) {
				problem.setProperty("errors",
						List.of(Map.of("field", fieldOf(unreadable), "message", "has the wrong type or format")));
			}
		}
		return response;
	}

	/** One entry per bad field (the first message wins), so a form can show it next to its input (A4, U1). */
	private static List<Map<String, String>> fieldErrors(MethodArgumentNotValidException e) {
		Map<String, String> firstMessagePerField = new LinkedHashMap<>();
		e.getBindingResult().getFieldErrors()
			.forEach(error -> firstMessagePerField.putIfAbsent(error.getField(), String.valueOf(error.getDefaultMessage())));
		return firstMessagePerField.entrySet().stream()
			.map(entry -> Map.of("field", entry.getKey(), "message", entry.getValue()))
			.toList();
	}

	/** The JSON property the parser choked on (e.g. a date without an offset), if it can tell. */
	private static String fieldOf(HttpMessageNotReadableException e) {
		if (e.getCause() instanceof JacksonException jackson && !jackson.getPath().isEmpty()) {
			return jackson.getPath().getLast().getPropertyName();
		}
		return null;
	}

	private static ErrorCode codeFor(Exception e, HttpStatusCode status) {
		if (e instanceof HttpMessageNotReadableException) {
			return ErrorCode.MALFORMED_REQUEST;
		}
		if (e instanceof MethodArgumentNotValidException || e instanceof HandlerMethodValidationException
				|| e instanceof TypeMismatchException) {
			return ErrorCode.VALIDATION_FAILED;
		}
		if (e instanceof NoResourceFoundException) {
			return ErrorCode.NOT_FOUND;
		}
		if (e instanceof HttpRequestMethodNotSupportedException) {
			return ErrorCode.METHOD_NOT_ALLOWED;
		}
		if (e instanceof HttpMediaTypeNotSupportedException) {
			return ErrorCode.UNSUPPORTED_MEDIA_TYPE;
		}
		return status.is4xxClientError() ? ErrorCode.BAD_REQUEST : ErrorCode.INTERNAL_ERROR;
	}

	private static ResponseEntity<ProblemDetail> problem(ErrorCode code, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
		problem.setProperty("code", code.name());
		return ResponseEntity.status(code.status()).body(problem);
	}

}
