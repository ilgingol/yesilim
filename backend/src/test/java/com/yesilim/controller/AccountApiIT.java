package com.yesilim.controller;

import com.yesilim.client.CitySearchClient.City;
import com.yesilim.exception.ExternalServiceException;
import com.yesilim.model.DailyWeather;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Şehir arama, konum değiştirme ve konuma göre hava tahmini uçlarının entegrasyon testi. */
class AccountApiIT extends ApiIntegrationTest {

    private String token;

    @BeforeEach
    void loginAsAyse() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
    }

    @Test
    void newUserStartsWithDefaultCity() throws Exception {
        mvc.perform(withToken(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location.cityName").value("İstanbul"))
                .andExpect(jsonPath("$.location.latitude").value(41.01))
                .andExpect(jsonPath("$.locationChosen").value(false));
    }

    @Test
    void citySearchReturnsMatches() throws Exception {
        when(citySearchClient.search("Ankara"))
                .thenReturn(List.of(new City("Ankara", "Ankara", "Türkiye", 39.92, 32.85)));

        mvc.perform(withToken(get("/api/cities").param("query", " Ankara "), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Ankara"))
                .andExpect(jsonPath("$[0].country").value("Türkiye"))
                .andExpect(jsonPath("$[0].latitude").value(39.92));
    }

    @Test
    void tooShortQueryIsNotSentToExternalService() throws Exception {
        mvc.perform(withToken(get("/api/cities").param("query", "A"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        verify(citySearchClient, never()).search(anyString());
    }

    @Test
    void unavailableCitySearchReturns503ProblemDetail() throws Exception {
        when(citySearchClient.search("Ankara"))
                .thenThrow(new ExternalServiceException("Open-Meteo Geocoding", "istek başarısız"));

        mvc.perform(withToken(get("/api/cities").param("query", "Ankara"), token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Dış servis kullanılamıyor"))
                .andExpect(jsonPath("$.detail")
                        .value("Open-Meteo Geocoding şu anda yanıt vermiyor, lütfen daha sonra tekrar deneyin"));
    }

    @Test
    void changeLocationIsPersistedAndReturned() throws Exception {
        mvc.perform(withToken(put("/api/me/location"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cityName": " İzmir ", "latitude": 38.42, "longitude": 27.14}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location.cityName").value("İzmir"));

        mvc.perform(withToken(get("/api/auth/me"), token))
                .andExpect(jsonPath("$.location.cityName").value("İzmir"))
                .andExpect(jsonPath("$.location.longitude").value(27.14))
                .andExpect(jsonPath("$.locationChosen").value(true));
    }

    @Test
    void confirmingDefaultCityMarksLocationAsChosen() throws Exception {
        mvc.perform(withToken(put("/api/me/location"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cityName\": \"İstanbul\", \"latitude\": 41.01, \"longitude\": 28.98}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location.cityName").value("İstanbul"))
                .andExpect(jsonPath("$.locationChosen").value(true));
    }

    @Test
    void nearestCityReturnsProvinceWithUsersOwnCoordinates() throws Exception {
        mvc.perform(withToken(get("/api/cities/nearest").param("latitude", "39.9234").param("longitude", "32.8567"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ankara"))
                .andExpect(jsonPath("$.latitude").value(39.92))
                .andExpect(jsonPath("$.longitude").value(32.86));
        verify(citySearchClient, never()).search(anyString());
    }

    @Test
    void nearestCityAbroadIs404AndInvalidCoordinatesAre400() throws Exception {
        mvc.perform(withToken(get("/api/cities/nearest").param("latitude", "51.51").param("longitude", "-0.13"), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Bu konumun yakınında bilinen bir il yok; şehrinizi arayarak seçin"));
        mvc.perform(withToken(get("/api/cities/nearest").param("latitude", "95").param("longitude", "30"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.latitude").exists());
        mvc.perform(withToken(get("/api/cities/nearest").param("latitude", "abc").param("longitude", "30"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(withToken(get("/api/cities/nearest").param("latitude", "40"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidLocationIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(withToken(put("/api/me/location"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cityName": "", "latitude": 95, "longitude": -200}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cityName").exists())
                .andExpect(jsonPath("$.errors.latitude").exists())
                .andExpect(jsonPath("$.errors.longitude").exists());
    }

    @Test
    void forecastEndpointReturnsDailyForecast() throws Exception {
        LocalDate today = TODAY;
        when(weatherService.getForecast(any())).thenReturn(List.of(new DailyWeather(today, 18.5, 2.0)));

        mvc.perform(withToken(get("/api/me/forecast"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].date").value(today.toString()))
                .andExpect(jsonPath("$[0].maxTemperature").value(18.5));
    }

    @Test
    void accountEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/cities").param("query", "Ankara")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/forecast")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/cities/nearest").param("latitude", "40").param("longitude", "30"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/me/location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cityName\": \"Ankara\", \"latitude\": 39.92, \"longitude\": 32.85}"))
                .andExpect(status().isUnauthorized());
    }
}
