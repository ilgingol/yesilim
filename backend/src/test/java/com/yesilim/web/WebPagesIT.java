package com.yesilim.web;

import com.yesilim.model.DailyWeather;
import com.yesilim.weather.CitySearchService.City;
import com.yesilim.weather.ExternalServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web sayfalarının (hava şeridi, gübreleme, şehir seçimi) entegrasyon testi. */
class WebPagesIT extends ApiIntegrationTest {

    private MockHttpSession session;

    @BeforeEach
    void loginThroughForm() throws Exception {
        register("ayse@ornek.com", "Ayşe");
        session = (MockHttpSession) mvc.perform(post("/login").with(csrf())
                        .param("email", "ayse@ornek.com")
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void homePageShowsForecastAndCurrentCity() throws Exception {
        when(weatherService.getForecast(any())).thenReturn(List.of(new DailyWeather(LocalDate.now(), 23.4, 7.5)));

        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"forecast\"")))
                .andExpect(content().string(containsString("23°")))
                .andExpect(content().string(containsString("🌧️")))
                .andExpect(content().string(containsString("📍 İstanbul")));
    }

    @Test
    void homePageExplainsWhenForecastIsUnavailable() throws Exception {
        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hava durumu şu anda alınamıyor")));
    }

    @Test
    void plantWithFertilizingIntervalShowsFertilizeButton() throws Exception {
        mvc.perform(post("/plants").with(csrf()).session(session)
                        .param("name", "Limon")
                        .param("wateringIntervalDays", "3")
                        .param("lastWatered", LocalDate.now().toString())
                        .param("fertilizingIntervalDays", "30")
                        .param("lastFertilized", ""))
                .andExpect(redirectedUrl("/"));

        mvc.perform(get("/").session(session))
                .andExpect(content().string(containsString("Gübreledim")))
                .andExpect(content().string(containsString("Henüz gübrelenmedi")));
    }

    @Test
    void searchAndSelectCity() throws Exception {
        when(citySearchService.search("Ankara"))
                .thenReturn(List.of(new City("Ankara", "Ankara", "Türkiye", 39.92, 32.85)));

        mvc.perform(get("/settings").param("query", "Ankara").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ankara, Türkiye")))
                .andExpect(content().string(containsString("Seç")));

        mvc.perform(post("/settings/location").with(csrf()).session(session)
                        .param("cityName", "Ankara")
                        .param("latitude", "39.92")
                        .param("longitude", "32.85"))
                .andExpect(redirectedUrl("/settings?saved"));

        mvc.perform(get("/").session(session))
                .andExpect(content().string(containsString("📍 Ankara")));
    }

    @Test
    void citySearchErrorIsShownOnPage() throws Exception {
        when(citySearchService.search("Ankara")).thenThrow(new ExternalServiceException("Geocoding", "kapalı"));

        mvc.perform(get("/settings").param("query", "Ankara").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Şehir arama servisi şu anda yanıt vermiyor")));
    }

    @Test
    void invalidLocationIsNotSaved() throws Exception {
        mvc.perform(post("/settings/location").with(csrf()).session(session)
                        .param("cityName", "Hatalı")
                        .param("latitude", "120")
                        .param("longitude", "32.85"))
                .andExpect(redirectedUrl("/settings?invalid"));

        mvc.perform(get("/settings").session(session))
                .andExpect(content().string(containsString("İstanbul")));
    }
}
