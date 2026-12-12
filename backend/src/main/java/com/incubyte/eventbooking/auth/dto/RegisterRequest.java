package com.incubyte.eventbooking.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.incubyte.eventbooking.common.MaxUtf8Bytes;

/** No role field on purpose: a caller can never choose their own role (A2). */
public record RegisterRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Email @Size(max = 254) String email,
		@NotNull @Size(min = 8, max = 72) @MaxUtf8Bytes(72) String password) {

	public RegisterRequest {
		email = email == null ? null : email.trim();
	}

}
