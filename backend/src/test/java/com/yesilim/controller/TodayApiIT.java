package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Bugün" paneli API'sinin entegrasyon testi. */
class TodayApiIT extends ApiIntegrationTest {

    private String token;

    @BeforeEach
    void loginAsAyse() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    private void createPlant(String name, int interval, LocalDate lastWatered) throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "%s", "wateringIntervalDays": %d, "outdoor": false, "lastWatered": "%s"}
                                """, name, interval, lastWatered)))
                .andExpect(status().isCreated());
    }

    @Test
    void newUserHasNoTasks() throws Exception {
        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(TODAY.toString()))
                .andExpect(jsonPath("$.location.cityName").value("İstanbul"))
                .andExpect(jsonPath("$.plantCount").value(0))
                .andExpect(jsonPath("$.tasks", hasSize(0)))
                .andExpect(jsonPath("$.upcoming", hasSize(0)));
    }

    @Test
    void dueAndUpcomingPlantsAreListed() throws Exception {
        LocalDate today = TODAY;
        createPlant("Fesleğen", 2, today.minusDays(5));   // 3 gün gecikmiş
        createPlant("Aloe", 10, today.minusDays(8));      // 2 gün sonra
        createPlant("Kaktüs", 30, today);                 // listelerde yok

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plantCount").value(3))
                .andExpect(jsonPath("$.tasks", hasSize(1)))
                .andExpect(jsonPath("$.tasks[0].plantName").value("Fesleğen"))
                .andExpect(jsonPath("$.tasks[0].type").value("WATERED"))
                .andExpect(jsonPath("$.tasks[0].overdue").value(true))
                .andExpect(jsonPath("$.upcoming", hasSize(1)))
                .andExpect(jsonPath("$.upcoming[0].plantName").value("Aloe"));
    }

    @Test
    void wateringRemovesTaskFromToday() throws Exception {
        createPlant("Fesleğen", 2, TODAY.minusDays(5));
        String id = JsonPath.read(
                mvc.perform(withToken(get("/api/today"), token)).andReturn().getResponse().getContentAsString(),
                "$.tasks[0].plantId").toString();

        mvc.perform(withToken(post("/api/plants/{id}/water", id), token)).andExpect(status().isOk());

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(jsonPath("$.tasks", hasSize(0)));
    }

    @Test
    void todaysWeatherComesFromForecast() throws Exception {
        LocalDate today = TODAY;
        when(weatherService.getForecast(any())).thenReturn(List.of(new DailyWeather(today, 27.5, 1.2)));

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weather.maxTemperature").value(27.5))
                .andExpect(jsonPath("$.forecast", hasSize(1)))
                .andExpect(jsonPath("$.current").doesNotExist());
    }

    @Test
    void currentWeatherIsReturnedWhenAvailable() throws Exception {
        when(weatherService.getCurrent(any())).thenReturn(Optional.of(new CurrentWeather(-0.4, -3.3, 4.6, "Open-Meteo")));

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.temperature").value(-0.4))
                .andExpect(jsonPath("$.current.feelsLike").value(-3.3))
                .andExpect(jsonPath("$.current.windKmh").value(4.6))
                .andExpect(jsonPath("$.current.source").value("Open-Meteo"));
    }

    @Test
    void frostAlertForOutdoorPlantsAndSeason() throws Exception {
        mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Domates", "wateringIntervalDays": 2, "outdoor": true, "lastWatered": "%s"}
                                """, TODAY)))
                .andExpect(status().isCreated());
        createPlant("Orkide", 7, TODAY);
        when(weatherService.getForecast(any())).thenReturn(List.of(
                new DailyWeather(TODAY, 14, 6.0, 0, 12.0),
                new DailyWeather(TODAY.plusDays(1), 5, -2.6, 0, 20.0)));

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.season").value("SPRING"))
                .andExpect(jsonPath("$.forecast[1].minTemperature").value(-2.6))
                .andExpect(jsonPath("$.alerts", hasSize(1)))
                .andExpect(jsonPath("$.alerts[0].type").value("FROST"))
                .andExpect(jsonPath("$.alerts[0].severity").value("DANGER"))
                .andExpect(jsonPath("$.alerts[0].date").value(TODAY.plusDays(1).toString()))
                .andExpect(jsonPath("$.alerts[0].plantNames", hasSize(1)))
                .andExpect(jsonPath("$.alerts[0].plantNames[0]").value("Domates"));
    }

    @Test
    void requiresToken() throws Exception {
        mvc.perform(get("/api/today")).andExpect(status().isUnauthorized());
    }
}
