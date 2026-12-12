package com.incubyte.eventbooking.auth.dto;

import java.time.Instant;

import com.incubyte.eventbooking.auth.AuthResult;
import com.incubyte.eventbooking.auth.Role;
import com.incubyte.eventbooking.auth.User;

public record AuthResponse(String token, String tokenType, Instant expiresAt, UserView user) {

	public static AuthResponse from(AuthResult result) {
		return new AuthResponse(result.token().value(), "Bearer", result.token().expiresAt(), UserView.from(result.user()));
	}

	/** The public view of a user: never includes the password hash (A5). */
	public record UserView(long id, String name, String email, Role role) {

		static UserView from(User user) {
			return new UserView(user.id(), user.name(), user.email(), user.role());
		}

	}

}
