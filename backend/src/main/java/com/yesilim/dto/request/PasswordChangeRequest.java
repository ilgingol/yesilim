package com.yesilim.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Şifre değiştirme isteği. Oturum açıkken unutulmuş bir cihazdan şifrenin değiştirilememesi için mevcut şifre de istenir.
 * Yeni şifre için kayıttaki kural geçerlidir (BCrypt yalnızca ilk 72 baytı dikkate alır).
 */
public record PasswordChangeRequest(
        @NotBlank(message = "Mevcut şifre gerekli")
        String currentPassword,

        @NotBlank(message = "Yeni şifre gerekli")
        @Size(min = 8, max = 72, message = "Şifre 8–72 karakter olmalı")
        String newPassword) {
}
