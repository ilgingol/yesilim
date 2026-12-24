package com.yesilim.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ad ve şifre değiştirme uçlarının (PUT /api/me/name, PUT /api/me/password) entegrasyon testi. */
class ProfileApiIT extends ApiIntegrationTest {

    private static final String NEW_PASSWORD = "yepyeni-sifre-456";

    private String token;

    @BeforeEach
    void createAccount() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    @Test
    void nameIsChangedAndTrimmed() throws Exception {
        mvc.perform(withToken(put("/api/me/name"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\": \"  Ayşe Yılmaz \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Ayşe Yılmaz"));

        mvc.perform(withToken(get("/api/auth/me"), token)).andExpect(jsonPath("$.displayName").value("Ayşe Yılmaz"));
    }

    @Test
    void blankOrTooLongNameIsRejectedWithFieldError() throws Exception {
        mvc.perform(withToken(put("/api/me/name"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.displayName").value("Ad gerekli"));
        mvc.perform(withToken(put("/api/me/name"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(json("{\"displayName\": \"%s\"}", "a".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.displayName").value("Ad en fazla 100 karakter olabilir"));
    }

    @Test
    void afterPasswordChangeOnlyTheNewPasswordWorks() throws Exception {
        mvc.perform(withToken(put("/api/me/password"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}", PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"email\": \"ayse@ornek.com\", \"password\": \"%s\"}", PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"email\": \"ayse@ornek.com\", \"password\": \"%s\"}", NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString());
    }

    @Test
    void wrongCurrentPasswordIsRejectedAndPasswordStaysTheSame() throws Exception {
        mvc.perform(withToken(put("/api/me/password"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"yanlis-sifre\", \"newPassword\": \"%s\"}", NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").value("Mevcut şifre yanlış"));

        login("ayse@ornek.com");
    }

    @Test
    void newPasswordMustBeValidAndDifferent() throws Exception {
        mvc.perform(withToken(put("/api/me/password"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"kisa\"}", PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").value("Şifre 8–72 karakter olmalı"));
        mvc.perform(withToken(put("/api/me/password"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}", PASSWORD, PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").value("Yeni şifre mevcut şifreyle aynı olamaz"));
    }

    @Test
    void guessingTheCurrentPasswordLocksLikeLogin() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(withToken(put("/api/me/password"), token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json("{\"currentPassword\": \"tahmin-%d\", \"newPassword\": \"%s\"}", i, NEW_PASSWORD)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(withToken(put("/api/me/password"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}", PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mvc.perform(put("/api/me/name").contentType(MediaType.APPLICATION_JSON).content("{\"displayName\": \"Biri\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}", PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }
}
