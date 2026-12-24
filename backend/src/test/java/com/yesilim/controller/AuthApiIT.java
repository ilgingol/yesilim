package com.yesilim.controller;

import com.yesilim.security.LoginAttemptGuard;
import com.yesilim.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kayıt, giriş ve token doğrulamasının uçtan uca (HTTP → veritabanı) entegrasyon testi. */
class AuthApiIT extends ApiIntegrationTest {

    @Autowired
    private JwtEncoder jwtEncoder;

    @Test
    void registerCreatesUserWithoutExposingPasswordHash() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "Ayse@Ornek.com", "password": "gizli-sifre-123", "displayName": "Ayşe"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.email").value("ayse@ornek.com"))
                .andExpect(jsonPath("$.displayName").value("Ayşe"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        assertThat(userRepository.findByEmail("ayse@ornek.com"))
                .hasValueSatisfying(u -> assertThat(u.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD));
    }

    @Test
    void duplicateEmailIsRejectedWithConflict() throws Exception {
        register("ayse@ornek.com", "Ayşe");

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "AYSE@ornek.com", "password": "baska-sifre-1", "displayName": "Başka"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("E-posta zaten kayıtlı"));
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "gecersiz", "password": "kisa", "displayName": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.displayName").exists());
    }

    @Test
    void loginReturnsBearerTokenThatIdentifiesUser() throws Exception {
        register("ayse@ornek.com", "Ayşe");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ayse@ornek.com", "password": "gizli-sifre-123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").exists());

        String token = login("ayse@ornek.com");
        mvc.perform(withToken(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ayse@ornek.com"))
                .andExpect(jsonPath("$.displayName").value("Ayşe"));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        register("ayse@ornek.com", "Ayşe");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ayse@ornek.com", "password": "yanlis-sifre"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-posta veya şifre hatalı"));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "yok@ornek.com", "password": "yanlis-sifre"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-posta veya şifre hatalı"));
    }

    @Test
    void requestWithoutTokenGetsTurkishProblemDetails() throws Exception {
        mvc.perform(get("/api/plants"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Giriş gerekli"))
                .andExpect(jsonPath("$.detail").value("Bu işlem için giriş yapmalısınız"))
                .andExpect(jsonPath("$.instance").value("/api/plants"));
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = registerAndLogin("ayse@ornek.com", "Ayşe");
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        mvc.perform(withToken(get("/api/auth/me"), tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Oturum geçersiz"));
        mvc.perform(withToken(get("/api/auth/me"), "rastgele-metin")).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        register("ayse@ornek.com", "Ayşe");
        long userId = userRepository.findByEmail("ayse@ornek.com").orElseThrow().getId();
        Instant issuedAt = TODAY.atTime(9, 0).atZone(ZONE).toInstant().minus(2, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(TokenService.ISSUER)
                .subject("ayse@ornek.com")
                .claim(TokenService.USER_ID_CLAIM, userId)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(1, ChronoUnit.HOURS))
                .build();
        String expired = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mvc.perform(withToken(get("/api/auth/me"), expired))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer error=\"invalid_token\"")))
                .andExpect(jsonPath("$.title").value("Oturum geçersiz"))
                // Nedeni (süre dolması) gövdede iç ayrıntı olarak görünmez
                .andExpect(jsonPath("$.detail").value("Oturumunuzun süresi dolmuş ya da geçersiz; lütfen tekrar giriş yapın"));
    }

    @Test
    void tooManyWrongPasswordsLockLoginWithTooManyRequests() throws Exception {
        register("ayse@ornek.com", "Ayşe");
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "ayse@ornek.com", "password": "yanlis-sifre"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        // Kilit sürerken doğru şifre de reddedilir; e-postanın büyük/küçük harfi kilidi aşmaya yetmez.
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email": "AYSE@ornek.com", "password": "%s"}
                                """, PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Çok fazla deneme"))
                .andExpect(jsonPath("$.detail").value(
                        "Çok fazla hatalı giriş denemesi yapıldı. Lütfen 15 dakika sonra tekrar deneyin."));

        // Başka bir hesap etkilenmez.
        registerAndLogin("mehmet@ornek.com", "Mehmet");
    }
}
