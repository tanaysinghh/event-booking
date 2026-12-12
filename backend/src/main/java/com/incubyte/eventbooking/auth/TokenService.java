package com.incubyte.eventbooking.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

	static final Duration LIFETIME = Duration.ofMinutes(60);

	private final JwtEncoder encoder;

	private final Clock clock;

	public TokenService(JwtEncoder encoder, Clock clock) {
		this.encoder = encoder;
		this.clock = clock;
	}

	public IssuedToken issue(User user) {
		Instant now = clock.instant();
		Instant expiresAt = now.plus(LIFETIME);
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(String.valueOf(user.id()))
			.claim("role", user.role().name())
			.issuedAt(now)
			.expiresAt(expiresAt)
			.build();
		String value = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
		return new IssuedToken(value, expiresAt);
	}

}
