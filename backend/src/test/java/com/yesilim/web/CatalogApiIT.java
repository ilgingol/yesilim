package com.yesilim.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bitki kataloğu ve bitkinin katalogdaki türe bağlanmasının entegrasyon testi. */
class CatalogApiIT extends ApiIntegrationTest {

    private static final long FESLEGEN = 1L;

    private String token;

    @BeforeEach
    void loginAsAyse() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    private String plantJson(String name, Long speciesId) {
        return json("""
                {"name": "%s", "wateringIntervalDays": 2, "outdoor": false, "lastWatered": "%s", "speciesId": %s}
                """, name, TODAY, speciesId);
    }

    @Test
    void catalogIsListedInTurkishAlphabeticalOrder() throws Exception {
        mvc.perform(withToken(get("/api/species"), token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-cache")))
                .andExpect(header().exists("ETag"))
                .andExpect(jsonPath("$", hasSize(119)))
                // Türkçe sırada "Ç", "C"den sonra ve "D"den önce gelir: Açelya, Adaçayı, Afrika menekşesi…
                .andExpect(jsonPath("$[0].commonName").value("Açelya"))
                .andExpect(jsonPath("$[1].commonName").value("Adaçayı"))
                .andExpect(jsonPath("$[2].commonName").value("Afrika menekşesi"))
                .andExpect(jsonPath("$[?(@.slug == 'cilek')].category").value("VEGETABLE"))
                .andExpect(jsonPath("$[?(@.slug == 'monstera')].toxicToPets").value(true))
                .andExpect(jsonPath("$[?(@.slug == 'orkide')].light").value("BRIGHT"));
    }

    @Test
    void plantCanBeLinkedToCatalogSpecies() throws Exception {
        String body = mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Mutfaktaki fesleğen", FESLEGEN)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.speciesId").value(FESLEGEN))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.parse(body).read("$.id", Long.class);

        mvc.perform(withToken(put("/api/plants/{id}", id), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Mutfaktaki fesleğen", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.speciesId").doesNotExist());
    }

    @Test
    void unknownSpeciesIsRejectedWithFieldError() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Gizemli bitki", 999L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.speciesId").value("Katalogda böyle bir bitki türü yok"));
    }

    @Test
    void catalogRequiresToken() throws Exception {
        mvc.perform(get("/api/species")).andExpect(status().isUnauthorized());
    }

    @Test
    void unchangedCatalogIsNotDownloadedAgain() throws Exception {
        String etag = mvc.perform(withToken(get("/api/species"), token))
                .andReturn().getResponse().getHeader("ETag");

        mvc.perform(withToken(get("/api/species"), token).header("If-None-Match", etag))
                .andExpect(status().isNotModified());
    }
}
