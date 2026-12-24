package com.yesilim.dto.response;

import java.time.Instant;

/** Başarılı girişte dönen erişim token'ı. */
public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {

    public static TokenResponse bearer(String token, Instant expiresAt) {
        return new TokenResponse(token, "Bearer", expiresAt);
    }
}
