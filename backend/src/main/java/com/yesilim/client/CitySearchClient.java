package com.yesilim.client;

import com.yesilim.exception.ExternalServiceException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;

/**
 * Şehir adından koordinat bulur (geocoding). Open-Meteo Geocoding API kullanılır: ücretsizdir, anahtar gerektirmez
 * ve Türkçe şehir adlarını destekler.
 */
@Service
public class CitySearchClient {

    static final String NAME = "Open-Meteo Geocoding";
    static final int MAX_RESULTS = 5;

    private final RestClient restClient;

    @Autowired
    public CitySearchClient(RestClient.Builder builder,
                             @Value("${yesilim.geocoding.base-url:https://geocoding-api.open-meteo.com}") String baseUrl) {
        this(builder.baseUrl(baseUrl).requestFactory(WeatherProvider.requestFactoryWithTimeouts()).build());
    }

    CitySearchClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /** Arama sonucu: şehir, bağlı olduğu bölge (il/eyalet), ülke ve koordinatlar. */
    public record City(String name, String region, String country, double latitude, double longitude) {
    }

    /**
     * @throws ExternalServiceException arama servisine ulaşılamazsa
     */
    public List<City> search(String query) {
        JsonNode root;
        try {
            root = restClient.get()
                    .uri(uri -> uri.path("/v1/search")
                            .queryParam("name", query.trim())
                            .queryParam("count", MAX_RESULTS)
                            .queryParam("language", "tr")
                            .queryParam("format", "json")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw new ExternalServiceException(NAME, "istek başarısız (" + e.getClass().getSimpleName() + ")", e);
        }
        return parse(root);
    }

    static List<City> parse(JsonNode root) {
        List<City> cities = new ArrayList<>();
        if (root == null || !root.path("results").isArray()) {
            return cities; // Sonuç bulunamadığında API "results" alanını hiç göndermez.
        }
        for (JsonNode r : root.get("results")) {
            cities.add(new City(
                    r.path("name").asText(),
                    r.path("admin1").asText(null),
                    r.path("country").asText(null),
                    r.path("latitude").asDouble(),
                    r.path("longitude").asDouble()));
        }
        return cities;
    }
}
