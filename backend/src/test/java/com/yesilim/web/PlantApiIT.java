package com.yesilim.web;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import com.yesilim.repository.CareEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bitki API'sinin entegrasyon testi: Controller → Service → Repository → veritabanı zinciri
 * gerçek güvenlik yapılandırmasıyla (JWT) birlikte çalıştırılır.
 */
class PlantApiIT extends ApiIntegrationTest {

    private String token;

    @Autowired
    private CareEventRepository careEventRepository;

    @BeforeEach
    void loginAsAyse() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    private String plantJson(String name, int interval, boolean outdoor, LocalDate lastWatered) {
        return json("""
                {"name": "%s", "wateringIntervalDays": %d, "outdoor": %b, "lastWatered": "%s"}
                """, name, interval, outdoor, lastWatered);
    }

    private long createPlant(String accessToken, String name) throws Exception {
        String body = mvc.perform(withToken(post("/api/plants"), accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson(name, 3, false, LocalDate.now())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(body).read("$.id", Long.class);
    }

    @Test
    void createAndListPlant() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Fesleğen", 2, false, LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Fesleğen"))
                .andExpect(jsonPath("$.owner").doesNotExist());

        mvc.perform(withToken(get("/api/plants"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].plan.nextWatering").value(LocalDate.now().plusDays(2).toString()));
    }

    @Test
    void forecastAffectsOutdoorPlantPlan() throws Exception {
        LocalDate today = LocalDate.now();
        when(weatherService.getForecast(any())).thenReturn(List.of(new DailyWeather(today.plusDays(1), 18, 20)));

        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Domates", 1, true, today)))
                .andExpect(status().isCreated());

        mvc.perform(withToken(get("/api/plants"), token))
                .andExpect(jsonPath("$[0].plan.nextWatering").value(today.plusDays(2).toString()))
                .andExpect(jsonPath("$[0].plan.reason", containsString("Yağmur")));
    }

    @Test
    void invalidPlantIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("", 0, false, LocalDate.now())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.wateringIntervalDays").exists());
    }

    @Test
    void tooLongNameIsRejected() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("a".repeat(101), 3, false, LocalDate.now())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateWaterAndDeletePlant() throws Exception {
        long id = createPlant(token, "Aloe");

        mvc.perform(withToken(put("/api/plants/{id}", id), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Aloe Vera", 10, false, LocalDate.now().minusDays(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Aloe Vera"));

        mvc.perform(withToken(post("/api/plants/{id}/water", id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastWatered").value(LocalDate.now().toString()));

        mvc.perform(withToken(delete("/api/plants/{id}", id), token)).andExpect(status().isNoContent());
        mvc.perform(withToken(get("/api/plants/{id}", id), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Kayıt bulunamadı"));
    }

    @Test
    void careActionsAreRecordedInHistoryOncePerDay() throws Exception {
        long id = createPlant(token, "Fesleğen");
        mvc.perform(withToken(get("/api/plants/{id}/history", id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(withToken(post("/api/plants/{id}/water", id), token)).andExpect(status().isOk());
        mvc.perform(withToken(post("/api/plants/{id}/water", id), token)).andExpect(status().isOk());
        mvc.perform(withToken(post("/api/plants/{id}/fertilize", id), token)).andExpect(status().isOk());

        mvc.perform(withToken(get("/api/plants/{id}/history", id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("FERTILIZED"))
                .andExpect(jsonPath("$[0].date").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$[1].type").value("WATERED"));
    }

    @Test
    void historyIsPrivateAndDeletedWithPlant() throws Exception {
        long id = createPlant(token, "Fesleğen");
        mvc.perform(withToken(post("/api/plants/{id}/water", id), token)).andExpect(status().isOk());

        String mehmet = registerAndLogin("mehmet@ornek.com", "Mehmet");
        mvc.perform(withToken(get("/api/plants/{id}/history", id), mehmet)).andExpect(status().isNotFound());

        mvc.perform(withToken(delete("/api/plants/{id}", id), token)).andExpect(status().isNoContent());
        assertThat(careEventRepository.count()).isZero();
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/plants")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Fesleğen", 2, false, LocalDate.now())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersCannotSeeOrChangeEachOthersPlants() throws Exception {
        long aysePlant = createPlant(token, "Fesleğen");
        String mehmet = registerAndLogin("mehmet@ornek.com", "Mehmet");

        mvc.perform(withToken(get("/api/plants"), mehmet))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(withToken(get("/api/plants/{id}", aysePlant), mehmet)).andExpect(status().isNotFound());
        mvc.perform(withToken(put("/api/plants/{id}", aysePlant), mehmet)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Ele geçirildi", 3, false, LocalDate.now())))
                .andExpect(status().isNotFound());
        mvc.perform(withToken(post("/api/plants/{id}/water", aysePlant), mehmet)).andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/plants/{id}", aysePlant), mehmet)).andExpect(status().isNotFound());

        // Ayşe'nin bitkisi değişmeden duruyor.
        mvc.perform(withToken(get("/api/plants/{id}", aysePlant), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fesleğen"));
    }

    @Test
    void fertilizingScheduleAndFertilizeAction() throws Exception {
        LocalDate today = LocalDate.now();
        String body = mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Limon", "wateringIntervalDays": 3, "outdoor": false, "lastWatered": "%s",
                                 "fertilizingIntervalDays": 30, "lastFertilized": "%s"}
                                """, today, today.minusDays(10))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fertilizingIntervalDays").value(30))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.parse(body).read("$.id", Long.class);

        mvc.perform(withToken(get("/api/plants"), token))
                .andExpect(jsonPath("$[0].fertilizing.nextFertilizing").value(today.plusDays(20).toString()));

        mvc.perform(withToken(post("/api/plants/{id}/fertilize", id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastFertilized").value(today.toString()));
        mvc.perform(withToken(get("/api/plants"), token))
                .andExpect(jsonPath("$[0].fertilizing.nextFertilizing").value(today.plusDays(30).toString()));
    }

    @Test
    void plantWithoutFertilizingIntervalHasNoFertilizingPlan() throws Exception {
        createPlant(token, "Kaktüs");

        mvc.perform(withToken(get("/api/plants"), token))
                .andExpect(jsonPath("$[0].fertilizing").doesNotExist());
    }

    @Test
    void invalidFertilizingIntervalIsRejected() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Limon", "wateringIntervalDays": 3, "lastWatered": "%s", "fertilizingIntervalDays": 3}
                                """, LocalDate.now())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fertilizingIntervalDays").exists());
    }

    @Test
    void forecastIsRequestedForTheUsersCity() throws Exception {
        createPlant(token, "Fesleğen");
        mvc.perform(withToken(put("/api/me/location"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cityName": "Ankara", "latitude": 39.92, "longitude": 32.85}
                                """))
                .andExpect(status().isOk());

        mvc.perform(withToken(get("/api/plants"), token)).andExpect(status().isOk());

        verify(weatherService).getForecast(new Location("Ankara", 39.92, 32.85));
    }
}
