package com.yesilim.security;

import com.yesilim.model.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenServiceTest {

    private static final String SECRET = "test-icin-en-az-otuz-iki-karakterlik-anahtar";
    private static final Instant NOW = Instant.parse("2026-04-15T06:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final JwtConfig config = new JwtConfig();
    private final SecretKey key = JwtConfig.createSigningKey(SECRET);
    private final JwtDecoder decoder = config.jwtDecoder(key, CLOCK);

    private AppUser user() {
        AppUser user = new AppUser("ayse@ornek.com", "hash", "Ayşe", NOW);
        ReflectionTestUtils.setField(user, "id", 7L);
        return user;
    }

    private TokenService tokenService(SecretKey signingKey) {
        return new TokenService(config.jwtEncoder(signingKey), CLOCK, Duration.ofHours(8));
    }

    @Test
    void issuedTokenCarriesUserIdentityAndExpiry() {
        TokenService.IssuedToken token = tokenService(key).issue(user());

        Jwt jwt = decoder.decode(token.value());
        assertThat(jwt.getSubject()).isEqualTo("ayse@ornek.com");
        assertThat(jwt.<Number>getClaim(TokenService.USER_ID_CLAIM).longValue()).isEqualTo(7L);
        assertThat(jwt.getClaimAsString("iss")).isEqualTo(TokenService.ISSUER);
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(8)));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        SecretKey otherKey = JwtConfig.createSigningKey("baska-bir-gizli-anahtar-otuz-iki-karakter");
        String forged = tokenService(otherKey).issue(user()).value();

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiryIsCheckedWithTheApplicationClock() {
        String token = tokenService(key).issue(user()).value();
        Clock nineHoursLater = Clock.offset(CLOCK, Duration.ofHours(9));

        assertThat(decoder.decode(token).getSubject()).isEqualTo("ayse@ornek.com");
        assertThatThrownBy(() -> config.jwtDecoder(key, nineHoursLater).decode(token))
                .isInstanceOf(JwtException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void shortSecretIsRejectedAtStartup() {
        assertThatThrownBy(() -> JwtConfig.createSigningKey("kisa"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }

    @Test
    void missingSecretFallsBackToRandomKey() {
        assertThat(JwtConfig.createSigningKey("").getEncoded()).hasSize(JwtConfig.MIN_SECRET_BYTES);
        assertThat(JwtConfig.createSigningKey(null).getEncoded())
                .isNotEqualTo(JwtConfig.createSigningKey(null).getEncoded());
    }
}
