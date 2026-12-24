package com.yesilim.controller;

import com.yesilim.model.AppUser;
import com.yesilim.model.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rollerin birbirinden tamamen ayrı olduğunun entegrasyon testi: yönetici ve bahçıvan hesapları
 * kullanıcı uçlarına (bitkiler, bugün, takvim, istatistik, konum, sorular) erişemez; her rol yalnızca kendi
 * uçlarını kullanır. Ortak olanlar: oturum bilgisi, kataloğu okumak ve kendi adını/şifresini değiştirmek.
 */
class RoleSeparationIT extends ApiIntegrationTest {

    private String user;
    private String admin;
    private String gardener;

    @BeforeEach
    void createAccounts() throws Exception {
        user = registerAndLogin("ayse@ornek.com", "Ayşe");
        // Test yapılandırmasında kurucu@ornek.com yönetici olarak açılır.
        admin = registerAndLogin("kurucu@ornek.com", "Kurucu");
        gardener = registerAndLogin("bahcivan@ornek.com", "Bahçıvan Ali");
        AppUser account = userRepository.findByEmail("bahcivan@ornek.com").orElseThrow();
        account.changeRole(Role.GARDENER);
        userRepository.save(account);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "GET, /api/plants",
            "POST, /api/plants",
            "GET, /api/today",
            "GET, /api/calendar",
            "GET, /api/stats",
            "GET, /api/questions",
            "PUT, /api/me/location",
            "GET, /api/me/forecast",
            "GET, /api/cities?q=Ank",
    })
    void adminAndGardenerCannotUseUserEndpoints(String method, String path) throws Exception {
        mvc.perform(withToken(request(method, path), admin)).andExpect(status().isForbidden());
        mvc.perform(withToken(request(method, path), gardener)).andExpect(status().isForbidden());
    }

    @Test
    void userCanUseUserEndpoints() throws Exception {
        mvc.perform(withToken(get("/api/plants"), user)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/today"), user)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/stats"), user)).andExpect(status().isOk());
    }

    @Test
    void everyRoleCanReadItsOwnAccountAndTheCatalog() throws Exception {
        mvc.perform(withToken(get("/api/auth/me"), user)).andExpect(jsonPath("$.role").value("USER"));
        mvc.perform(withToken(get("/api/auth/me"), admin)).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(withToken(get("/api/auth/me"), gardener)).andExpect(jsonPath("$.role").value("GARDENER"));
        for (String token : new String[] {user, admin, gardener}) {
            mvc.perform(withToken(get("/api/species"), token)).andExpect(status().isOk());
        }
    }

    @Test
    void everyRoleCanChangeItsOwnNameAndPassword() throws Exception {
        String[][] accounts = {{user, "Ayşe Yılmaz"}, {admin, "Kurucu Selin"}, {gardener, "Ali Usta"}};
        for (String[] account : accounts) {
            mvc.perform(withToken(put("/api/me/name"), account[0])
                            .contentType(MediaType.APPLICATION_JSON).content(json("{\"displayName\": \"%s\"}", account[1])))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.displayName").value(account[1]));
            mvc.perform(withToken(put("/api/me/password"), account[0])
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json("{\"currentPassword\": \"%s\", \"newPassword\": \"baska-sifre-789\"}", PASSWORD)))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void rolesDoNotLeakIntoEachOthersPanels() throws Exception {
        mvc.perform(withToken(get("/api/admin/overview"), gardener))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Yetki yok"))
                .andExpect(jsonPath("$.detail").value("Hesabınızın bu işlem için yetkisi yok"));
        mvc.perform(withToken(get("/api/gardener/questions"), admin)).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/gardener/questions"), user)).andExpect(status().isForbidden());
    }

    @Test
    void roleChangeTakesEffectWithoutNewLogin() throws Exception {
        long userId = userRepository.findByEmail("ayse@ornek.com").orElseThrow().getId();
        mvc.perform(withToken(put("/api/admin/users/{id}/role", userId), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "GARDENER"}
                                """))
                .andExpect(status().isOk());

        // Aynı token ile: artık bahçıvan olduğu için kullanıcı uçlarına erişemez, bahçıvan uçlarına erişir.
        mvc.perform(withToken(get("/api/plants"), user)).andExpect(status().isForbidden());
        mvc.perform(withToken(get("/api/gardener/questions"), user)).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder request(String method, String path) {
        return switch (method) {
            case "GET" -> get(path);
            case "PUT" -> put(path).contentType(MediaType.APPLICATION_JSON).content("{}");
            default -> post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
        };
    }
}
