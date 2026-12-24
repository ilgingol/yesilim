package com.yesilim.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * React arayüzünün Spring Boot üzerinden sunulmasının entegrasyon testi.
 * Testlerde gerçek derlenmiş arayüz yerine src/test/resources/static/index.html kullanılır.
 */
class FrontendIT extends ApiIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"/", "/giris", "/kayit", "/bitkiler", "/bitkiler/yeni", "/bitkiler/42", "/bitkiler/42/duzenle",
        "/takvim", "/istatistik", "/yonetim", "/yonetim/kullanicilar", "/bahcivan", "/bahcivan/katalog", "/sorular",
        "/ayarlar"})
    void appRoutesAreServedByReact(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void indexIsPublicAndProtectedBySecurityHeaders() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    void dataIsStillProtectedByApiToken() throws Exception {
        mvc.perform(get("/api/plants")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownFilesAreNotFound() throws Exception {
        mvc.perform(get("/olmayan-dosya.js")).andExpect(status().isNotFound());
    }
}
