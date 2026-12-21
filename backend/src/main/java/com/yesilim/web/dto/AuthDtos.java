package com.yesilim.web.dto;

import com.yesilim.model.Location;
import com.yesilim.user.AppUser;
import com.yesilim.user.Role;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Kimlik doğrulama API'sinin istek ve yanıt modelleri. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "E-posta gerekli") String email,
            @NotBlank(message = "Şifre gerekli") String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {
        public static TokenResponse bearer(String token, Instant expiresAt) {
            return new TokenResponse(token, "Bearer", expiresAt);
        }
    }

    /** Kullanıcı bilgisi; şifre özeti hiçbir yanıtta yer almaz. */
    public record UserResponse(Long id, String email, String displayName, Location location, Role role,
                               boolean locationChosen) {
        public static UserResponse of(AppUser user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getLocation(), user.getRole(),
                    user.isLocationChosen());
        }
    }
}
