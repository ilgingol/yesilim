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
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoWeatherProviderTest {

    private static final Location ANKARA = new Location("Ankara", 39.93, 32.85);

    private MockRestServiceServer server;
    private OpenMeteoWeatherProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://meteo.test");
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new OpenMeteoWeatherProvider(builder.build());
    }

    @Test
    void forecastRequestAsksForSevenDaysInLocalTime() {
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast")))
                .andExpect(queryParam("latitude", "39.93"))
                .andExpect(queryParam("forecast_days", "7"))
                .andExpect(queryParam("timezone", "auto"))
                .andRespond(withSuccess("""
                        {"daily": {"time": ["2026-04-15"], "temperature_2m_max": [18.0], "precipitation_sum": [0.0]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(provider.fetchForecast(ANKARA)).containsExactly(new DailyWeather(LocalDate.of(2026, 4, 15), 18.0, 0.0));
        assertThat(provider.name()).isEqualTo("Open-Meteo");
        server.verify();
    }

    @Test
    void serverErrorOrEmptyForecastBecomesExternalServiceError() {
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast"))).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        assertThatThrownBy(() -> provider.fetchForecast(ANKARA))
                .isInstanceOf(ExternalServiceException.class).hasMessageContaining("istek başarısız");

        server.reset();
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> provider.fetchForecast(ANKARA))
                .isInstanceOf(ExternalServiceException.class).hasMessageContaining("yanıtta tahmin verisi yok");
    }

    @Test
    void currentWeatherIsFetchedAndMissingDataIsAnError() {
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast")))
                .andExpect(queryParam("current", "temperature_2m,apparent_temperature,wind_speed_10m"))
                .andRespond(withSuccess("{\"current\": {\"temperature_2m\": 12.5, \"wind_speed_10m\": 8.0}}",
                        MediaType.APPLICATION_JSON));
        assertThat(provider.fetchCurrent(ANKARA)).isEqualTo(new CurrentWeather(12.5, null, 8.0, "Open-Meteo"));

        server.reset();
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast")))
                .andRespond(withSuccess("{\"current\": {}}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> provider.fetchCurrent(ANKARA)).hasMessageContaining("yanıtta anlık hava verisi yok");

        server.reset();
        server.expect(requestTo(startsWith("https://meteo.test/v1/forecast"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> provider.fetchCurrent(ANKARA)).isInstanceOf(ExternalServiceException.class);
    }

    @Test
    void parsesMinimumTemperatureAndWindWhenPresent() throws Exception {
        String json = """
                {"daily": {
                   "time": ["2026-12-22", "2026-12-23"],
                   "temperature_2m_max": [6.0, 4.5],
                   "temperature_2m_min": [-1.5, null],
                   "precipitation_sum": [0.0, 2.1],
                   "wind_speed_10m_max": [62.3, 18.0]
                }}
                """;

        List<DailyWeather> result = OpenMeteoWeatherProvider.parse(new ObjectMapper().readTree(json));

        assertThat(result).containsExactly(
                new DailyWeather(LocalDate.of(2026, 12, 22), 6.0, -1.5, 0.0, 62.3),
                new DailyWeather(LocalDate.of(2026, 12, 23), 4.5, null, 2.1, 18.0));
    }

    /** Eski biçimdeki yanıt (en düşük sıcaklık ve rüzgâr yok) de okunur; eksik alanlar boş kalır. */
    @Test
    void parsesDailyForecast() throws Exception {
        String json = """
                {"daily": {
                   "time": ["2026-06-10", "2026-06-11"],
                   "temperature_2m_max": [24.5, 31.2],
                   "precipitation_sum": [0.0, 7.4]
                }}
                """;

        List<DailyWeather> result = OpenMeteoWeatherProvider.parse(new ObjectMapper().readTree(json));

        assertThat(result).containsExactly(
                new DailyWeather(LocalDate.of(2026, 6, 10), 24.5, 0.0),
                new DailyWeather(LocalDate.of(2026, 6, 11), 31.2, 7.4));
    }

    @Test
    void missingDailyGivesEmptyList() throws Exception {
        assertThat(OpenMeteoWeatherProvider.parse(new ObjectMapper().readTree("{}"))).isEmpty();
        assertThat(OpenMeteoWeatherProvider.parse(null)).isEmpty();
    }

    @Test
    void parsesCurrentWeather() throws Exception {
        String json = """
                {"current": {"time": "2026-12-21T01:15", "temperature_2m": -0.4,
                             "apparent_temperature": -3.3, "wind_speed_10m": 4.6}}
                """;

        assertThat(OpenMeteoWeatherProvider.parseCurrent(new ObjectMapper().readTree(json)))
                .isEqualTo(new CurrentWeather(-0.4, -3.3, 4.6, "Open-Meteo"));
        assertThat(OpenMeteoWeatherProvider.parseCurrent(new ObjectMapper().readTree("{\"current\": {}}"))).isNull();
        assertThat(OpenMeteoWeatherProvider.parseCurrent(null)).isNull();
    }
}
