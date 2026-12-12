package com.incubyte.eventbooking.auth;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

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

	/** Compared against when the email is unknown, so every failed login costs one BCrypt check (A6). */
	private final String unknownUserHash;

	public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.clock = clock;
		this.unknownUserHash = encoder.encode("no-such-user-placeholder");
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
		Optional<User> found = users.findByEmail(normalize(email));
		// Always run one BCrypt check, so an unknown email is not answered measurably faster than a wrong password.
		boolean passwordMatches = encoder.matches(password, found.map(User::passwordHash).orElse(unknownUserHash));
		User user = found.filter(match -> passwordMatches)
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect."));
		return new AuthResult(tokens.issue(user), user);
	}

	/** Emails are compared case-insensitively by storing them trimmed and lower-cased (A3). */
	static String normalize(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

}
