package com.yesilim.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.exception.ExternalServiceException;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

/** OpenWeatherMap yanıtının okunması ve HTTP isteğinin doğru kurulması (gerçek ağ kullanılmaz). */
class OpenWeatherMapProviderTest {

    /**
     * İstanbul (UTC+3) için 3 saatlik tahminler. 1781125200 = 2026-06-10 21:00 UTC = 2026-06-11 00:00 yerel saat;
     * bu nedenle ilk iki kayıt 10 Haziran'a, sonraki ikisi 11 Haziran'a düşer. Rüzgâr m/sn gelir, km/s'e çevrilir.
     */
    private static final String FORECAST_JSON = """
            {"cod": "200",
             "city": {"name": "Istanbul", "timezone": 10800},
             "list": [
               {"dt": 1781114400, "main": {"temp_max": 24.1, "temp_min": 18.2}, "wind": {"speed": 3.0}},
               {"dt": 1781125199, "main": {"temp_max": 21.0, "temp_min": 16.4}, "wind": {"speed": 5.5}, "rain": {"3h": 1.2}},
               {"dt": 1781125200, "main": {"temp_max": 19.5, "temp_min": 12.9}, "wind": {"speed": 2.0}, "rain": {"3h": 3.0}},
               {"dt": 1781136000, "main": {"temp_max": 27.8, "temp_min": 20.0}, "wind": {"speed": 4.25},
                "rain": {"3h": 2.25}, "snow": {"3h": 0.5}}
             ]}
            """;

    private static final Location ISTANBUL = new Location("İstanbul", 41.01, 28.98);

    private MockRestServiceServer server;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://owm.test");
        server = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    @Test
    void groupsThreeHourlyEntriesIntoLocalDays() throws Exception {
        List<DailyWeather> days = OpenWeatherMapProvider.parse(new ObjectMapper().readTree(FORECAST_JSON));

        assertThat(days).containsExactly(
                new DailyWeather(LocalDate.of(2026, 6, 10), 24.1, 16.4, 1.2, 19.8),
                new DailyWeather(LocalDate.of(2026, 6, 11), 27.8, 12.9, 5.8, 15.3));
    }

    @Test
    void unusableResponseGivesEmptyList() throws Exception {
        assertThat(OpenWeatherMapProvider.parse(null)).isEmpty();
        assertThat(OpenWeatherMapProvider.parse(new ObjectMapper().readTree("{\"cod\": \"200\"}"))).isEmpty();
    }

    @Test
    void sendsCoordinatesMetricUnitsAndApiKey() {
        server.expect(requestTo(startsWith("https://owm.test/data/2.5/forecast")))
                .andExpect(queryParam("lat", "41.01"))
                .andExpect(queryParam("lon", "28.98"))
                .andExpect(queryParam("units", "metric"))
                .andExpect(queryParam("appid", "test-anahtari"))
                .andRespond(withSuccess(FORECAST_JSON, MediaType.APPLICATION_JSON));

        List<DailyWeather> forecast = new OpenWeatherMapProvider(restClient, "test-anahtari").fetchForecast(ISTANBUL);

        assertThat(forecast).hasSize(2);
        server.verify();
    }

    @Test
    void invalidApiKeyIsReportedWithoutLeakingTheKey() {
        server.expect(requestTo(startsWith("https://owm.test/data/2.5/forecast")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        OpenWeatherMapProvider provider = new OpenWeatherMapProvider(restClient, "gizli-anahtar");

        assertThatThrownBy(() -> provider.fetchForecast(ISTANBUL))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining(OpenWeatherMapProvider.NAME)
                .hasMessageNotContaining("gizli-anahtar");
    }

    @Test
    void emptyForecastIsTreatedAsFailure() {
        server.expect(requestTo(startsWith("https://owm.test/data/2.5/forecast")))
                .andRespond(withSuccess("{\"cod\": \"200\", \"list\": []}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> new OpenWeatherMapProvider(restClient, "anahtar").fetchForecast(ISTANBUL))
                .isInstanceOf(ExternalServiceException.class);
    }

    @Test
    void providerIsDisabledWithoutApiKey() {
        assertThat(new OpenWeatherMapProvider(restClient, "").isEnabled()).isFalse();
        assertThat(new OpenWeatherMapProvider(restClient, "   ").isEnabled()).isFalse();
        assertThat(new OpenWeatherMapProvider(restClient, null).isEnabled()).isFalse();
        assertThat(new OpenWeatherMapProvider(restClient, "anahtar").isEnabled()).isTrue();
    }

    @Test
    void parsesCurrentWeatherAndConvertsWindToKmh() throws Exception {
        String json = """
                {"main": {"temp": -0.8, "feels_like": -4.1}, "wind": {"speed": 2.5}, "name": "Ankara"}
                """;

        assertThat(OpenWeatherMapProvider.parseCurrent(new ObjectMapper().readTree(json)))
                .isEqualTo(new CurrentWeather(-0.8, -4.1, 9.0, "OpenWeatherMap"));
        assertThat(OpenWeatherMapProvider.parseCurrent(new ObjectMapper().readTree("{\"cod\": 200}"))).isNull();
    }

    @Test
    void currentWeatherRequestUsesWeatherEndpoint() {
        server.expect(requestTo(startsWith("https://owm.test/data/2.5/weather")))
                .andExpect(queryParam("lat", "41.01"))
                .andExpect(queryParam("units", "metric"))
                .andRespond(withSuccess("""
                        {"main": {"temp": 12.3}}
                        """, MediaType.APPLICATION_JSON));

        CurrentWeather current = new OpenWeatherMapProvider(restClient, "test-anahtari").fetchCurrent(ISTANBUL);

        assertThat(current.temperature()).isEqualTo(12.3);
        assertThat(current.feelsLike()).isNull();
        server.verify();
    }
}
