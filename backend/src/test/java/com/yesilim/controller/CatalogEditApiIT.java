package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.model.AppUser;
import com.yesilim.model.Role;
import com.yesilim.repository.PlantSpeciesRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bahçıvanın katalog düzenlemesi ve diğer rollerin bu uçlara erişememesi. */
class CatalogEditApiIT extends ApiIntegrationTest {

    private static final String SPECIES = """
            {"commonName": "%s", "scientificName": "Camellia japonica", "category": "FLOWERING",
             "wateringIntervalDays": 4, "fertilizingIntervalDays": 21, "light": "BRIGHT", "difficulty": "MEDIUM",
             "toxicToPets": false, "outdoorFriendly": true, "careTip": "Tomurcukken yerini değiştirmeyin."}
            """;

    @Autowired
    private PlantSpeciesRepository speciesRepository;

    private String gardener;
    private String user;
    private String admin;

    @BeforeEach
    void createAccounts() throws Exception {
        register("bahcivan@ornek.com", "Bahçıvan");
        AppUser account = userRepository.findByEmail("bahcivan@ornek.com").orElseThrow();
        account.changeRole(Role.GARDENER);
        userRepository.save(account);
        gardener = login("bahcivan@ornek.com");
        user = registerAndLogin("ayse@ornek.com", "Ayşe");
        admin = registerAndLogin("kurucu@ornek.com", "Kurucu");
    }

    /** Diğer testler 32 türlük kataloğa güvendiği için eklenen türler silinir. */
    @AfterEach
    void removeAddedSpecies() {
        plantRepository.deleteAll();
        speciesRepository.findAll().stream().filter(s -> s.getId() >= 1000).forEach(speciesRepository::delete);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"POST, /api/catalog/species", "PUT, /api/catalog/species/1", "DELETE, /api/catalog/species/1"})
    void onlyGardenerMayEditCatalog(String method, String path) throws Exception {
        mvc.perform(withToken(request(method, path), user)).andExpect(status().isForbidden());
        mvc.perform(withToken(request(method, path), admin)).andExpect(status().isForbidden());
        mvc.perform(request(method, path)).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder request(String method, String path) {
        return switch (method) {
            case "PUT" -> put(path).contentType(MediaType.APPLICATION_JSON).content("{}");
            case "POST" -> post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
            default -> delete(path);
        };
    }

    @Test
    void gardenerAddsEditsAndDeletesSpecies() throws Exception {
        String body = mvc.perform(withToken(post("/api/catalog/species"), gardener)
                        .contentType(MediaType.APPLICATION_JSON).content(json(SPECIES, "Kamelya")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("kamelya"))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.parse(body).read("$.id", Long.class);
        assertThat(id).isGreaterThanOrEqualTo(1000);

        // Yeni tür herkesin kataloğunda görünür
        mvc.perform(withToken(get("/api/species"), user))
                .andExpect(jsonPath("$", hasSize(120)))
                .andExpect(jsonPath("$[?(@.id == %d)].commonName".formatted(id)).value(contains("Kamelya")));

        mvc.perform(withToken(put("/api/catalog/species/{id}", id), gardener)
                        .contentType(MediaType.APPLICATION_JSON).content(json(SPECIES, "Kamelya (Japon gülü)")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commonName").value("Kamelya (Japon gülü)"))
                .andExpect(jsonPath("$.slug").value("kamelya"));

        mvc.perform(withToken(delete("/api/catalog/species/{id}", id), gardener)).andExpect(status().isNoContent());
        mvc.perform(withToken(get("/api/species"), user)).andExpect(jsonPath("$", hasSize(119)));
    }

    @Test
    void speciesValidationAndDuplicateNames() throws Exception {
        mvc.perform(withToken(post("/api/catalog/species"), gardener)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(SPECIES, "").replace("\"wateringIntervalDays\": 4", "\"wateringIntervalDays\": 90")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.commonName").value("Tür adı gerekli"))
                .andExpect(jsonPath("$.errors.wateringIntervalDays").value("Sulama aralığı 1–60 gün olmalı"));
        // Katalogda "Fesleğen" var; büyük/küçük harf farkı aynı ad sayılır
        mvc.perform(withToken(post("/api/catalog/species"), gardener)
                        .contentType(MediaType.APPLICATION_JSON).content(json(SPECIES, "FESLEĞEN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.commonName").value("Bu adda bir tür zaten var"));
    }

    @Test
    void speciesUsedByPlantsCannotBeDeleted() throws Exception {
        mvc.perform(withToken(post("/api/plants"), user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Balkon fesleğeni", "wateringIntervalDays": 2, "outdoor": true,
                                 "lastWatered": "%s", "speciesId": 1}
                                """, TODAY)))
                .andExpect(status().isCreated());

        mvc.perform(withToken(delete("/api/catalog/species/1"), gardener))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Bu türe bağlı 1 bitki var; silmek yerine bilgilerini düzenleyin"));
        mvc.perform(withToken(delete("/api/catalog/species/999999"), gardener)).andExpect(status().isNotFound());
    }
}
