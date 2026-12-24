package com.yesilim.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bozuk isteklerin de diğer hatalar gibi RFC 7807 biçiminde (application/problem+json) yanıtlanması.
 * İstemci her hatayı aynı biçimde okuyabilmeli; iç ayrıntı (ayrıştırıcı mesajı, sınıf adı) dışarı sızmamalı.
 */
class ApiErrorsIT extends ApiIntegrationTest {

    private String token;

    @BeforeEach
    void loginUser() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    @Test
    void malformedJsonGetsProblemDetail() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Domates\", "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Geçersiz istek"))
                .andExpect(jsonPath("$.detail").value("İstek gövdesi okunamadı; geçerli bir JSON gönderin"));
    }

    @Test
    void wrongFieldTypeDoesNotLeakParserDetails() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Domates", "wateringIntervalDays": "üç"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("İstek gövdesi okunamadı; geçerli bir JSON gönderin"));
    }

    @Test
    void nonNumericIdInPathGetsFieldError() throws Exception {
        mvc.perform(withToken(get("/api/plants/abc"), token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.id").value("Geçersiz değer"));
    }

    @Test
    void nonNumericQueryParameterGetsFieldError() throws Exception {
        mvc.perform(withToken(get("/api/stats").param("days", "abc"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.days").value("Geçersiz değer"));
    }

    @Test
    void unsupportedMethodGetsMethodNotAllowed() throws Exception {
        // Yöntem uyuşmazlığı controller seçilmeden önce oluşur; yine de yanıt diğer hatalarla aynı biçimdedir.
        mvc.perform(withToken(patch("/api/plants"), token))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Desteklenmeyen metot"))
                .andExpect(jsonPath("$.detail").value("PATCH bu adreste kullanılamaz"))
                .andExpect(header().string("Allow", "GET, POST"));
    }

    @Test
    void unknownApiAddressGetsTurkishNotFound() throws Exception {
        mvc.perform(withToken(get("/api/plants/1/olmayan-adres"), token))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Adres bulunamadı"))
                .andExpect(jsonPath("$.detail").value("Böyle bir adres yok: /api/plants/1/olmayan-adres"))
                .andExpect(jsonPath("$.timestamp").doesNotExist());
    }

    @Test
    void nonJsonBodyGetsUnsupportedMediaType() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("Domates"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
