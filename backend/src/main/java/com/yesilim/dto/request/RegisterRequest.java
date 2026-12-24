package com.yesilim.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Kayıt isteği. Hem JSON API'de hem web formunda kullanılır.
 * BCrypt yalnızca ilk 72 baytı dikkate aldığından şifre uzunluğu 72 ile sınırlıdır.
 */
public class RegisterRequest {

    @NotBlank(message = "E-posta gerekli")
    @Email(message = "Geçerli bir e-posta adresi girin")
    @Size(max = 254, message = "E-posta en fazla 254 karakter olabilir")
    private String email;

    @NotBlank(message = "Şifre gerekli")
    @Size(min = 8, max = 72, message = "Şifre 8–72 karakter olmalı")
    private String password;

    @NotBlank(message = "Ad gerekli")
    @Size(max = 100, message = "Ad en fazla 100 karakter olabilir")
    private String displayName;

    public RegisterRequest() {
    }

    public RegisterRequest(String email, String password, String displayName) {
        this.email = email;
        this.password = password;
        this.displayName = displayName;
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
}
