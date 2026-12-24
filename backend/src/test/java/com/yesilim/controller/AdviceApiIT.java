package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.model.AppUser;
import com.yesilim.model.Role;
import com.yesilim.repository.PlantQuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Bahçıvana Sor" akışı: kullanıcı sorar, bahçıvan yanıtlar, kullanıcı öneriyi uygular, yönetici sayıları görür. */
class AdviceApiIT extends ApiIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    @Autowired
    private PlantQuestionRepository questions;

    private String user;
    private String gardener;
    private String admin;
    private long plantId;

    @BeforeEach
    void createAccounts() throws Exception {
        user = registerAndLogin("ayse@ornek.com", "Ayşe");
        admin = registerAndLogin("kurucu@ornek.com", "Kurucu");
        gardener = registerAndLogin("bahcivan@ornek.com", "Bahçıvan Ali");
        AppUser account = userRepository.findByEmail("bahcivan@ornek.com").orElseThrow();
        account.changeRole(Role.GARDENER);
        userRepository.save(account);
        plantId = id(mvc.perform(withToken(post("/api/plants"), user).contentType(MediaType.APPLICATION_JSON)
                .content(json("""
                        {"name": "Fesleğen", "wateringIntervalDays": 2, "outdoor": false, "lastWatered": "%s", "speciesId": 1}
                        """, TODAY))));
    }

    private static long id(ResultActions result) throws Exception {
        return JsonPath.parse(result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .read("$.id", Long.class);
    }

    private ResultActions ask(String token, String body) throws Exception {
        return mvc.perform(withToken(post("/api/plants/{id}/questions", plantId), token)
                .contentType(MediaType.APPLICATION_JSON).content(json("{\"body\": \"%s\"}", body)));
    }

    private ResultActions answer(String token, long questionId, String interval) throws Exception {
        return mvc.perform(withToken(put("/api/gardener/questions/{id}/answer", questionId), token)
                .contentType(MediaType.APPLICATION_JSON).content(json("""
                        {"diagnosis": "Fazla sulama", "answer": "Toprak kurumadan sulamayın.", "suggestedIntervalDays": %s}
                        """, interval)));
    }

    @Test
    void fullFlowFromQuestionToAppliedSuggestion() throws Exception {
        mvc.perform(withToken(post("/api/plants/{id}/water", plantId), user)).andExpect(status().isOk());
        long question = id(ask(user, "Yaprakları sarardı, ne yapmalıyım?"));

        // Bahçıvan soruyu bitkinin bilgileriyle görür; soran kişinin e-postası paylaşılmaz
        mvc.perform(withToken(get("/api/gardener/questions"), gardener))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].askerName").value("Ayşe"))
                .andExpect(content().string(not(containsString("ayse@ornek.com"))));
        mvc.perform(withToken(get("/api/gardener/questions/{id}", question), gardener))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.plant.wateringIntervalDays").value(2))
                .andExpect(jsonPath("$.summary.plant.speciesId").value(1))
                .andExpect(jsonPath("$.recentCare[0].type").value("WATERED"));

        answer(gardener, question, "5").andExpect(status().isOk());
        mvc.perform(withToken(get("/api/gardener/questions"), gardener)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(withToken(get("/api/gardener/questions?answered=true"), gardener)).andExpect(jsonPath("$", hasSize(1)));

        // Yanıt okunmamış görünür, sayfa açılınca okundu olur
        mvc.perform(withToken(get("/api/questions"), user))
                .andExpect(jsonPath("$[0].gardenerName").value("Bahçıvan Ali"))
                .andExpect(jsonPath("$[0].diagnosis").value("Fazla sulama"))
                .andExpect(jsonPath("$[0].seenAt").value(nullValue()));
        mvc.perform(withToken(post("/api/questions/seen"), user)).andExpect(status().isNoContent());
        mvc.perform(withToken(get("/api/questions"), user)).andExpect(jsonPath("$[0].seenAt").value(notNullValue()));

        // Öneri uygulanınca bitkinin sulama aralığı değişir ve sonraki sulama ertelenir
        mvc.perform(withToken(post("/api/questions/{id}/apply", question), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentIntervalDays").value(5));
        mvc.perform(withToken(get("/api/plants"), user))
                .andExpect(jsonPath("$[0].plant.wateringIntervalDays").value(5))
                .andExpect(jsonPath("$[0].plan.nextWatering").value(TODAY.plusDays(5).toString()));
        mvc.perform(withToken(post("/api/questions/{id}/apply", question), user)).andExpect(status().isConflict());

        mvc.perform(withToken(get("/api/admin/overview"), admin))
                .andExpect(jsonPath("$.openQuestions").value(0))
                .andExpect(jsonPath("$.answeredQuestions").value(1))
                .andExpect(jsonPath("$.averageAnswerHours").value(0.0));
    }

    @Test
    void onlyGardenerSeesAndAnswersQuestions() throws Exception {
        long question = id(ask(user, "Soru"));
        for (String token : new String[]{user, admin}) {
            mvc.perform(withToken(get("/api/gardener/questions"), token)).andExpect(status().isForbidden());
            mvc.perform(withToken(get("/api/gardener/questions/{id}/photo", question), token)).andExpect(status().isForbidden());
            answer(token, question, "5").andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/gardener/questions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/questions")).andExpect(status().isUnauthorized());
    }

    @Test
    void usersCannotReachEachOthersQuestions() throws Exception {
        long question = id(ask(user, "Soru"));
        answer(gardener, question, "5").andExpect(status().isOk());
        String other = registerAndLogin("mehmet@ornek.com", "Mehmet");

        ask(other, "Başkasının bitkisi").andExpect(status().isNotFound());
        mvc.perform(withToken(get("/api/questions"), other)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(withToken(post("/api/questions/{id}/apply", question), other)).andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/questions/{id}", question), other)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOpenQuestionPerPlantAndOnlyOpenQuestionsCanBeWithdrawn() throws Exception {
        long first = id(ask(user, "İlk soru"));
        ask(user, "İkinci soru").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Bu bitki için yanıt bekleyen bir sorunuz zaten var"));
        mvc.perform(withToken(delete("/api/questions/{id}", first), user)).andExpect(status().isNoContent());

        long second = id(ask(user, "İkinci soru"));
        answer(gardener, second, "null").andExpect(status().isOk());
        answer(gardener, second, "null").andExpect(status().isConflict());
        mvc.perform(withToken(delete("/api/questions/{id}", second), user)).andExpect(status().isConflict());
        mvc.perform(withToken(post("/api/questions/{id}/apply", second), user)).andExpect(status().isConflict());
    }

    @Test
    void questionAndAnswerAreValidated() throws Exception {
        ask(user, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.body").value("Soru boş olamaz"));
        ask(user, "a".repeat(1001)).andExpect(status().isBadRequest());
        long question = id(ask(user, "Soru"));
        answer(gardener, question, "61").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.suggestedIntervalDays").value("Sulama aralığı 1–60 gün olmalı"));
        mvc.perform(withToken(put("/api/gardener/questions/{id}/answer", question), gardener)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.diagnosis").value("Teşhis boş olamaz"));
        answer(gardener, 999_999, "5").andExpect(status().isNotFound());
    }

    @Test
    void gardenerSeesThePhotoOfTheAskedPlant() throws Exception {
        long question = id(ask(user, "Soru"));
        mvc.perform(withToken(get("/api/gardener/questions/{id}/photo", question), gardener)).andExpect(status().isNotFound());
        mvc.perform(withToken(multipart(HttpMethod.PUT, "/api/plants/{id}/photo", plantId)
                .file(new MockMultipartFile("file", "f.png", "image/png", PNG)), user)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/gardener/questions/{id}/photo", question), gardener))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(content().bytes(PNG));
    }

    @Test
    void deletingPlantDeletesQuestionsAndDeletingGardenerKeepsAnswers() throws Exception {
        long question = id(ask(user, "Soru"));
        answer(gardener, question, "5").andExpect(status().isOk());

        userRepository.delete(userRepository.findByEmail("bahcivan@ornek.com").orElseThrow());
        mvc.perform(withToken(get("/api/questions"), user))
                .andExpect(jsonPath("$[0].answer").value("Toprak kurumadan sulamayın."))
                .andExpect(jsonPath("$[0].gardenerName").value(nullValue()));

        mvc.perform(withToken(delete("/api/plants/{id}", plantId), user)).andExpect(status().is2xxSuccessful());
        assertThat(questions.count()).isZero();
    }
}
