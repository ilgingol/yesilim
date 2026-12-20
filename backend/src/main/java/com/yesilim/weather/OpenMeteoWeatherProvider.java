package com.yesilim.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Yedek hava durumu servisi: Open-Meteo (https://open-meteo.com). Ücretsizdir ve API anahtarı gerektirmez;
 * ana servis kullanılamadığında devreye girer.
 */
@Component
@Order(2)
public class OpenMeteoWeatherProvider implements WeatherProvider {

    static final String NAME = "Open-Meteo";

    private final RestClient restClient;

    @Autowired
    public OpenMeteoWeatherProvider(RestClient.Builder builder,
                                    @Value("${yesilim.weather.open-meteo.base-url:https://api.open-meteo.com}") String baseUrl) {
        this(builder.baseUrl(baseUrl).requestFactory(WeatherProvider.requestFactoryWithTimeouts()).build());
    }

    /** Testler için: hazır bir RestClient ile oluşturur. */
    OpenMeteoWeatherProvider(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<DailyWeather> fetchForecast(Location location) {
        JsonNode root;
        try {
            root = restClient.get()
                    .uri(uri -> uri.path("/v1/forecast")
                            .queryParam("latitude", location.latitude())
                            .queryParam("longitude", location.longitude())
                            .queryParam("daily", "temperature_2m_max,precipitation_sum")
                            .queryParam("timezone", "auto")
                            .queryParam("forecast_days", 7)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw new ExternalServiceException(NAME, "istek başarısız (" + e.getClass().getSimpleName() + ")", e);
        }
        List<DailyWeather> forecast = parse(root);
        if (forecast.isEmpty()) {
            throw new ExternalServiceException(NAME, "yanıtta tahmin verisi yok");
        }
        return forecast;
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
