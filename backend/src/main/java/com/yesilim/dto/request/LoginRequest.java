package com.yesilim.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Giriş isteği. */
public record LoginRequest(
        @NotBlank(message = "E-posta gerekli") String email,
        @NotBlank(message = "Şifre gerekli") String password) {
}
