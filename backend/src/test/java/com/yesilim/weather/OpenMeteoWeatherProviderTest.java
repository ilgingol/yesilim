package com.yesilim.weather;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.model.DailyWeather;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenMeteoWeatherProviderTest {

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
}
