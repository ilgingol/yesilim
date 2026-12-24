package com.yesilim.controller;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.Role;
import com.yesilim.repository.CareEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Yönetici rolü ve yönetici uçlarının entegrasyon testi. Test yapılandırmasında
 * {@code yesilim.admin.emails=kurucu@ornek.com} olduğundan bu adresle kayıt olan kullanıcı yöneticidir.
 */
class AdminApiIT extends ApiIntegrationTest {

    @Autowired
    private CareEventRepository careEventRepository;

    private String admin;
    private String user;

    @BeforeEach
    void createAccounts() throws Exception {
        admin = registerAndLogin("kurucu@ornek.com", "Kurucu");
        user = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    private long userId(String email) {
        return userRepository.findByEmail(email).orElseThrow().getId();
    }

    @Test
    void roleIsPartOfTheCurrentUser() throws Exception {
        mvc.perform(withToken(get("/api/auth/me"), admin)).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(withToken(get("/api/auth/me"), user)).andExpect(jsonPath("$.role").value("USER"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "GET, /api/admin/overview",
            "GET, /api/admin/users",
            "PUT, /api/admin/users/1/role",
    })
    void regularUserIsForbiddenAndAnonymousIsUnauthorized(String method, String path) throws Exception {
        mvc.perform(withToken(request(method, path), user)).andExpect(status().isForbidden());
        mvc.perform(request(method, path)).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder request(String method, String path) {
        return switch (method) {
            case "GET" -> get(path);
            case "PUT" -> put(path).contentType(MediaType.APPLICATION_JSON).content("{}");
            case "POST" -> post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
            default -> delete(path);
        };
    }

    @Test
    void adminListsUsersWithPlantCountsButNotTheirPlants() throws Exception {
        mvc.perform(withToken(post("/api/plants"), user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Fesleğen", "wateringIntervalDays": 2, "outdoor": false, "lastWatered": "%s"}
                                """, TODAY)))
                .andExpect(status().isCreated());
        careEventRepository.save(new CareEvent(plantRepository.findAll().getFirst(), CareType.WATERED, TODAY, Instant.EPOCH));

        mvc.perform(withToken(get("/api/admin/users"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.email == 'ayse@ornek.com')].plantCount").value(contains(1)))
                .andExpect(jsonPath("$[?(@.email == 'ayse@ornek.com')].lastCareOn").value(contains(TODAY.toString())))
                .andExpect(jsonPath("$[?(@.email == 'kurucu@ornek.com')].role").value(contains("ADMIN")))
                .andExpect(jsonPath("$[?(@.email == 'kurucu@ornek.com')].plantCount").value(contains(0)))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[0].plants").doesNotExist());
    }

    @Test
    void promotedUserGainsAndDemotedUserLosesAccessImmediately() throws Exception {
        long ayse = userId("ayse@ornek.com");

        mvc.perform(withToken(put("/api/admin/users/{id}/role", ayse), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        // Aynı token yeni yetkiyle çalışır: rol token'dan değil veritabanından okunur.
        mvc.perform(withToken(get("/api/admin/users"), user)).andExpect(status().isOk());

        mvc.perform(withToken(put("/api/admin/users/{id}/role", ayse), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"USER\"}"))
                .andExpect(status().isOk());
        mvc.perform(withToken(get("/api/admin/users"), user)).andExpect(status().isForbidden());
    }

    @Test
    void adminAppointsGardenerWhoCanEditCatalogButNotManageUsers() throws Exception {
        mvc.perform(withToken(put("/api/admin/users/{id}/role", userId("ayse@ornek.com")), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"GARDENER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("GARDENER"));

        mvc.perform(withToken(get("/api/admin/users"), user)).andExpect(status().isForbidden());
        // Yönetici kataloğu düzenleyemez; bu bahçıvanın işidir
        mvc.perform(withToken(delete("/api/catalog/species/999999"), admin)).andExpect(status().isForbidden());
        mvc.perform(withToken(delete("/api/catalog/species/999999"), user)).andExpect(status().isNotFound());
    }

    @Test
    void adminCannotChangeOwnRoleAndRoleIsValidated() throws Exception {
        mvc.perform(withToken(put("/api/admin/users/{id}/role", userId("kurucu@ornek.com")), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"USER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").value("Kendi rolünüzü değiştiremezsiniz"));
        mvc.perform(withToken(put("/api/admin/users/{id}/role", userId("ayse@ornek.com")), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").value("Rol gerekli"));
        mvc.perform(withToken(put("/api/admin/users/{id}/role", 999_999), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"ADMIN\"}"))
                .andExpect(status().isNotFound());
        org.assertj.core.api.Assertions.assertThat(userRepository.findByEmail("kurucu@ornek.com").orElseThrow().getRole())
                .isEqualTo(Role.ADMIN);
    }

    @Test
    void overviewSummarisesTheWholeApplication() throws Exception {
        mvc.perform(withToken(post("/api/plants"), user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Fesleğen", "wateringIntervalDays": 2, "outdoor": false,
                                 "lastWatered": "%s", "speciesId": 1}
                                """, TODAY)))
                .andExpect(status().isCreated());
        careEventRepository.save(new CareEvent(plantRepository.findAll().getFirst(), CareType.WATERED, TODAY, Instant.EPOCH));
        careEventRepository.save(new CareEvent(plantRepository.findAll().getFirst(), CareType.WATERED,
                TODAY.minusDays(40), Instant.EPOCH));

        mvc.perform(withToken(get("/api/admin/overview"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodDays").value(30))
                .andExpect(jsonPath("$.userCount").value(2))
                .andExpect(jsonPath("$.adminCount").value(1))
                .andExpect(jsonPath("$.gardenerCount").value(0))
                .andExpect(jsonPath("$.newUsers").value(2))
                .andExpect(jsonPath("$.activeUsers").value(1))
                .andExpect(jsonPath("$.plantCount").value(1))
                .andExpect(jsonPath("$.speciesCount").value(119))
                .andExpect(jsonPath("$.wateredCount").value(1))
                .andExpect(jsonPath("$.fertilizedCount").value(0))
                .andExpect(jsonPath("$.health.HEALTHY").value(1))
                .andExpect(jsonPath("$.topSpecies[0].commonName").value("Fesleğen"))
                .andExpect(jsonPath("$.topSpecies[0].plantCount").value(1));
    }
}
