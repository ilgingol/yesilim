package com.yesilim.weather;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.model.DailyWeather;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenMeteoWeatherProviderTest {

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
