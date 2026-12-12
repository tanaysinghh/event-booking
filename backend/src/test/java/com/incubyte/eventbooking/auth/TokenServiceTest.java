package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class TokenServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	private final SecretKey key = new SecretKeySpec(
			"test-only-signing-key-of-at-least-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256");

	@Test
	void tokenCarriesUserIdRoleAndExpiresAfter60Minutes() {
		TokenService tokens = new TokenService(NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build(),
				CLOCK);

		IssuedToken issued = tokens.issue(new User(42, "Admin", "admin@example.com", "hash", Role.ADMIN, NOW));
		Jwt jwt = decoderAt(CLOCK).decode(issued.value());

		assertThat(jwt.getSubject()).isEqualTo("42");
		assertThat(jwt.getClaimAsString("role")).isEqualTo("ADMIN");
		assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
		assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plusSeconds(3600)).isEqualTo(issued.expiresAt());
		assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
	}

	private NimbusJwtDecoder decoderAt(Clock clock) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		JwtTimestampValidator timestamps = new JwtTimestampValidator();
		timestamps.setClock(clock);
		decoder.setJwtValidator(timestamps);
		return decoder;
	}

}
