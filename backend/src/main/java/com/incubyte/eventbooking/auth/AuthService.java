package com.incubyte.eventbooking.auth;

import java.time.Clock;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;

@Service
public class AuthService {

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final TokenService tokens;

	private final Clock clock;

	public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.clock = clock;
	}

	/** Self-registration always creates a USER; admins exist only through the startup bootstrap (A2). */
	public AuthResult register(String name, String email, String password) {
		User user;
		try {
			user = users.insert(name, normalize(email), encoder.encode(password), Role.USER, clock.instant());
		}
		catch (DuplicateKeyException e) {
			// The unique constraint decides, so two simultaneous sign-ups with one email cannot both succeed.
			throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED, "An account with this email already exists.");
		}
		return new AuthResult(tokens.issue(user), user);
	}

	/** Unknown email and wrong password fail identically, so the API does not reveal who is registered (A6). */
	public AuthResult login(String email, String password) {
		User user = users.findByEmail(normalize(email))
			.filter(found -> encoder.matches(password, found.passwordHash()))
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect."));
		return new AuthResult(tokens.issue(user), user);
	}

	/** Emails are compared case-insensitively by storing them trimmed and lower-cased (A3). */
	static String normalize(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

}
