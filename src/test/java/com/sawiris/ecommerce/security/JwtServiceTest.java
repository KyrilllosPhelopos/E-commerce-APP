package com.sawiris.ecommerce.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

/** Plain unit tests: no Spring context, no database. */
class JwtServiceTest {

	private static final String KEY_A = "dGVzdC1vbmx5LWtleS1mb3ItdW5pdC10ZXN0cy0zMi1ieXRlcyEhIQ==";
	private static final String KEY_B = "YW5vdGhlci10ZXN0LWtleS1mb3ItdW5pdC10ZXN0cy0zMmJ5dGVz";
	private static final long ONE_HOUR = 60 * 60 * 1000L;

	private JwtService jwtService;
	private final UserDetails jane = User.withUsername("jane@example.com").password("x").roles("USER").build();
	private final UserDetails john = User.withUsername("john@example.com").password("x").roles("USER").build();

	@BeforeEach
	void setUp() {
		jwtService = newService(KEY_A);
	}

	private static JwtService newService(String key) {
		JwtService service = new JwtService();
		ReflectionTestUtils.setField(service, "secretKey", key);
		ReflectionTestUtils.setField(service, "expirationMs", ONE_HOUR);
		ReflectionTestUtils.setField(service, "refreshExpirationMs", 7 * 24 * ONE_HOUR);
		return service;
	}

	@Test
	void tokenCarriesUsernameAsSubject() {
		String token = jwtService.generateToken(jane);
		assertThat(jwtService.extractUsername(token)).isEqualTo("jane@example.com");
	}

	@Test
	void tokenIsValidOnlyForItsOwner() {
		String token = jwtService.generateToken(jane);
		assertThat(jwtService.isTokenValid(token, jane)).isTrue();
		assertThat(jwtService.isTokenValid(token, john)).isFalse();
	}

	@Test
	void tokenExpiresAfterConfiguredDuration() {
		long before = System.currentTimeMillis();
		String token = jwtService.generateToken(jane);
		Date expiration = jwtService.extractClaim(token, Claims::getExpiration);

		// Regression test: expiry used to be "now + now + 24h", i.e. decades in the future.
		assertThat(expiration.getTime())
				.isBetween(before + ONE_HOUR - 5_000, before + ONE_HOUR + 5_000);
	}

	@Test
	void tokenSignedWithAnotherKeyIsRejected() {
		String foreignToken = newService(KEY_B).generateToken(jane);
		assertThatThrownBy(() -> jwtService.extractUsername(foreignToken))
				.isInstanceOf(JwtException.class);
	}
}
