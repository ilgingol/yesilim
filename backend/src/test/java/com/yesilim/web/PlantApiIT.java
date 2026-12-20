package com.yesilim.web;

import com.yesilim.model.DailyWeather;
import com.yesilim.repository.PlantRepository;
import com.yesilim.service.WeatherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Entegrasyon testi: Controller -> Service -> Repository -> H2 veritabanı zinciri
 * gerçek Spring bağlamında birlikte çalıştırılır. Yalnızca dış hava durumu servisi sahtedir.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PlantApiIT {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PlantRepository repository;

    @MockitoBean
    private WeatherService weatherService;

    @BeforeEach
    void clean() {
        repository.deleteAll();
        when(weatherService.getForecast()).thenReturn(List.of());
    }

    private String plantJson(String name, int interval, boolean outdoor, LocalDate lastWatered) {
        return """
                {"name": "%s", "wateringIntervalDays": %d, "outdoor": %b, "lastWatered": "%s"}
                """.formatted(name, interval, outdoor, lastWatered);
    }

    @Test
    void createAndListPlant() throws Exception {
        mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Fesleğen", 2, false, LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Fesleğen"));

        mvc.perform(get("/api/plants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].plan.nextWatering").value(LocalDate.now().plusDays(2).toString()));
    }

    @Test
    void forecastAffectsOutdoorPlantPlan() throws Exception {
        LocalDate today = LocalDate.now();
        when(weatherService.getForecast()).thenReturn(List.of(new DailyWeather(today.plusDays(1), 18, 20)));

        mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Domates", 1, true, today)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/plants"))
                .andExpect(jsonPath("$[0].plan.nextWatering").value(today.plusDays(2).toString()))
                .andExpect(jsonPath("$[0].plan.reason", containsString("Yağmur")));
    }

    @Test
    void invalidPlantIsRejected() throws Exception {
        mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("", 0, false, LocalDate.now())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tooLongNameIsRejected() throws Exception {
        mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("a".repeat(101), 3, false, LocalDate.now())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void waterAndDeletePlant() throws Exception {
        String body = mvc.perform(post("/api/plants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plantJson("Aloe", 10, false, LocalDate.now().minusDays(5))))
                .andReturn().getResponse().getContentAsString();
        long id = com.jayway.jsonpath.JsonPath.parse(body).read("$.id", Long.class);

        mvc.perform(post("/api/plants/{id}/water", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastWatered").value(LocalDate.now().toString()));

        mvc.perform(delete("/api/plants/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/plants/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void homePageRenders() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yeşilim")));
    }
}
