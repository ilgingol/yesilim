package com.yesilim.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.exception.ExternalServiceException;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Ana hava durumu servisi: OpenWeatherMap "5 day / 3 hour forecast" (ücretsiz plan).
 * API anahtarı OPENWEATHERMAP_API_KEY ortam değişkeninden okunur; tanımlı değilse sağlayıcı devre dışıdır
 * ve doğrudan yedek servis (Open-Meteo) kullanılır.
 */
@Component
@Order(1)
public class OpenWeatherMapProvider implements WeatherProvider {

    static final String NAME = "OpenWeatherMap";

    private final RestClient restClient;
    private final String apiKey;

    @Autowired
    public OpenWeatherMapProvider(RestClient.Builder builder,
                                  @Value("${yesilim.weather.openweathermap.base-url:https://api.openweathermap.org}") String baseUrl,
                                  @Value("${yesilim.weather.openweathermap.api-key:}") String apiKey) {
        this(builder.baseUrl(baseUrl).requestFactory(WeatherProvider.requestFactoryWithTimeouts()).build(), apiKey);
    }

    /** Testler için: hazır bir RestClient ile oluşturur. */
    OpenWeatherMapProvider(RestClient restClient, String apiKey) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean isEnabled() {
        return !apiKey.isEmpty();
    }

    @Override
    public List<DailyWeather> fetchForecast(Location location) {
        JsonNode root;
        try {
            root = restClient.get()
                    .uri(uri -> uri.path("/data/2.5/forecast")
                            .queryParam("lat", location.latitude())
                            .queryParam("lon", location.longitude())
                            .queryParam("units", "metric")
                            .queryParam("appid", apiKey)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            // Mesaja istek adresi eklenmez: adres API anahtarını içerir ve loglara yazılmamalıdır.
            throw new ExternalServiceException(NAME, "istek başarısız (" + e.getClass().getSimpleName() + ")", e);
        }
        List<DailyWeather> forecast = parse(root);
        if (forecast.isEmpty()) {
            throw new ExternalServiceException(NAME, "yanıtta tahmin verisi yok");
        }
        return forecast;
    }

    /**
     * 3 saatlik tahminleri yerel güne göre gruplar: günün en yüksek sıcaklığı ve toplam yağış (yağmur + kar).
     * Tarihler, yanıttaki şehir saat dilimine (city.timezone, saniye) göre hesaplanır.
     */
    @Override
    public CurrentWeather fetchCurrent(Location location) {
        JsonNode root;
        try {
            root = restClient.get()
                    .uri(uri -> uri.path("/data/2.5/weather")
                            .queryParam("lat", location.latitude())
                            .queryParam("lon", location.longitude())
                            .queryParam("units", "metric")
                            .queryParam("appid", apiKey)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            // Mesaja istek adresi eklenmez: adres API anahtarını içerir ve loglara yazılmamalıdır.
            throw new ExternalServiceException(NAME, "istek başarısız (" + e.getClass().getSimpleName() + ")", e);
        }
        CurrentWeather current = parseCurrent(root);
        if (current == null) {
            throw new ExternalServiceException(NAME, "yanıtta anlık hava verisi yok");
        }
        return current;
    }

    /** "Current weather" yanıtı; sıcaklık yoksa {@code null}. Rüzgâr m/sn gelir, km/s'e çevrilir. */
    static CurrentWeather parseCurrent(JsonNode root) {
        JsonNode main = root == null ? null : root.get("main");
        if (main == null || !main.path("temp").isNumber()) {
            return null;
        }
        JsonNode feelsLike = main.path("feels_like");
        JsonNode wind = root.path("wind").path("speed");
        return new CurrentWeather(main.get("temp").asDouble(),
                feelsLike.isNumber() ? feelsLike.asDouble() : null,
                wind.isNumber() ? round(wind.asDouble() * METERS_PER_SECOND_TO_KMH) : null,
                NAME);
    }

    static List<DailyWeather> parse(JsonNode root) {
        if (root == null || !root.path("list").isArray()) {
            return List.of();
        }
        ZoneOffset offset = ZoneOffset.ofTotalSeconds(root.path("city").path("timezone").asInt(0));
        // [0] en yüksek sıcaklık, [1] toplam yağış, [2] en düşük sıcaklık, [3] en yüksek rüzgâr (m/sn)
        Map<LocalDate, double[]> days = new TreeMap<>();
        for (JsonNode entry : root.get("list")) {
            LocalDate date = Instant.ofEpochSecond(entry.path("dt").asLong()).atOffset(offset).toLocalDate();
            JsonNode main = entry.path("main");
            double precipitation = entry.path("rain").path("3h").asDouble(0) + entry.path("snow").path("3h").asDouble(0);
            double[] day = days.computeIfAbsent(date,
                    d -> new double[]{Double.NEGATIVE_INFINITY, 0, Double.POSITIVE_INFINITY, 0});
            day[0] = Math.max(day[0], main.path("temp_max").asDouble());
            day[1] += precipitation;
            day[2] = Math.min(day[2], main.path("temp_min").asDouble(main.path("temp_max").asDouble()));
            day[3] = Math.max(day[3], entry.path("wind").path("speed").asDouble(0));
        }
        return days.entrySet().stream()
                .map(e -> new DailyWeather(e.getKey(), e.getValue()[0], round(e.getValue()[2]),
                        round(e.getValue()[1]), round(e.getValue()[3] * METERS_PER_SECOND_TO_KMH)))
                .toList();
    }

    private static final double METERS_PER_SECOND_TO_KMH = 3.6;

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
