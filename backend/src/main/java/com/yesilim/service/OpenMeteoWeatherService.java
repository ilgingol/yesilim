package com.yesilim.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.model.DailyWeather;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Open-Meteo (https://open-meteo.com) ücretsizdir ve API anahtarı gerektirmez.
 */
@Service
public class OpenMeteoWeatherService implements WeatherService {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoWeatherService.class);

    private final RestClient restClient;
    private final double latitude;
    private final double longitude;

    public OpenMeteoWeatherService(RestClient.Builder builder,
                                   @Value("${yesilim.weather.base-url:https://api.open-meteo.com}") String baseUrl,
                                   @Value("${yesilim.weather.latitude}") double latitude,
                                   @Value("${yesilim.weather.longitude}") double longitude) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.latitude = latitude;
        this.longitude = longitude;
    }

    @Override
    public List<DailyWeather> getForecast() {
        try {
            JsonNode root = restClient.get()
                    .uri(uri -> uri.path("/v1/forecast")
                            .queryParam("latitude", latitude)
                            .queryParam("longitude", longitude)
                            .queryParam("daily", "temperature_2m_max,precipitation_sum")
                            .queryParam("timezone", "auto")
                            .queryParam("forecast_days", 7)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            return parse(root);
        } catch (Exception e) {
            log.warn("Hava durumu alınamadı, takvim hava durumu olmadan hesaplanacak: {}", e.getMessage());
            return List.of();
        }
    }

    static List<DailyWeather> parse(JsonNode root) {
        List<DailyWeather> result = new ArrayList<>();
        if (root == null || !root.has("daily")) {
            return result;
        }
        JsonNode daily = root.get("daily");
        JsonNode dates = daily.get("time");
        JsonNode temps = daily.get("temperature_2m_max");
        JsonNode rain = daily.get("precipitation_sum");
        for (int i = 0; i < dates.size(); i++) {
            result.add(new DailyWeather(
                    LocalDate.parse(dates.get(i).asText()),
                    temps.get(i).asDouble(),
                    rain.get(i).asDouble()));
        }
        return result;
    }
}
