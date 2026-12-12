package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.incubyte.eventbooking.support.ApiIT;

class SecurityIT extends ApiIT {

	@Test
	void aProtectedEndpointWithoutATokenReturns401Unauthenticated() {
		expectUnauthenticated(null);
	}

	@Test
	void aMalformedTokenReturns401Unauthenticated() {
		expectUnauthenticated("not-a-jwt");
	}

	@Test
	void aTokenSignedWithAnotherKeyReturns401Unauthenticated() {
		var otherKey = new SecretKeySpec("some-other-signing-key-of-32-bytes!!".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256");
		String forged = NimbusJwtEncoder.withSecretKey(otherKey).algorithm(MacAlgorithm.HS256).build()
			.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
					JwtClaimsSet.builder().subject("1").claim("role", "ADMIN")
						.issuedAt(clock.instant()).expiresAt(clock.instant().plusSeconds(600)).build()))
			.getTokenValue();

		expectUnauthenticated(forged);
	}

	@Test
	void anExpiredTokenReturns401Unauthenticated() {
		String token = userToken("asha@example.com");
		clock.advance(Duration.ofHours(2));

		expectUnauthenticated(token);
	}

	@Test
	void aValidTokenGetsPastSecurity() {
		String token = userToken("asha@example.com");

		int status = http.get().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(token))
			.exchange()
			.returnResult()
			.getStatus()
			.value();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void aUserCallingAnAdminOnlyEndpointGets403Forbidden() {
		String token = userToken("asha@example.com");

		var problem = http.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, bearer(token))
			.contentType(APPLICATION_JSON).body(Map.of())
			.exchange()
			.expectStatus().isForbidden()
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "FORBIDDEN").containsEntry("status", 403);
	}

	private void expectUnauthenticated(String token) {
		var request = http.get().uri("/api/events");
		if (token != null) {
			request = request.header(HttpHeaders.AUTHORIZATION, bearer(token));
		}
		var problem = request.exchange()
			.expectStatus().isUnauthorized()
			.expectHeader().contentType("application/problem+json")
			.expectBody(Map.class).returnResult().getResponseBody();

		assertThat(problem).containsEntry("code", "UNAUTHENTICATED").containsEntry("status", 401);
	}

}
