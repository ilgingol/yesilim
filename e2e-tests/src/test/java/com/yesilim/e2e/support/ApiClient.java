package com.yesilim.e2e.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Testlerin ön koşullarını (hazır kullanıcı, konum, bitki) uygulamanın REST API'si üzerinden kurar.
 * <p>
 * E2E testinin konusu olmayan adımlar tarayıcıda tek tek tıklanmaz: hem testler kısalır hem de bir senaryo,
 * yalnızca sınadığı akış bozulduğunda kırılır. Sınanan akışın kendisi her zaman tarayıcıdan yürütülür.
 */
public final class ApiClient {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newHttpClient();

    /** Yeni bir kullanıcı kaydeder ve giriş yapıp erişim token'ını döndürür. */
    public String registerAndLogin(String email, String displayName) {
        send("POST", "/api/auth/register", null,
                Map.of("email", email, "password", TestUsers.PASSWORD, "displayName", displayName), 201);
        return login(email);
    }

    public String login(String email) {
        return send("POST", "/api/auth/login", null, Map.of("email", email, "password", TestUsers.PASSWORD), 200)
                .get("accessToken").asText();
    }

    /** Hesap yoksa kaydeder (ör. her çalıştırmada aynı olan yönetici adresi), sonra giriş yapar. */
    public String ensureAccount(String email, String displayName) {
        HttpResponse<String> response = raw("POST", "/api/auth/register", null,
                Map.of("email", email, "password", TestUsers.PASSWORD, "displayName", displayName));
        if (response.statusCode() != 201 && response.statusCode() != 409) {
            throw new IllegalStateException("Kayıt başarısız: HTTP " + response.statusCode() + " " + response.body());
        }
        return login(email);
    }

    /** Yönetici olarak, token'ı verilen hesabın rolünü değiştirir (ör. {@code GARDENER}). */
    public void changeRole(String adminToken, String userToken, String role) {
        long userId = send("GET", "/api/auth/me", userToken, null, 200).get("id").asLong();
        send("PUT", "/api/admin/users/" + userId + "/role", adminToken, Map.of("role", role), 200);
    }

    /** Kullanıcının en son sorduğu sorunun kimliği. */
    public long latestQuestionId(String token) {
        JsonNode questions = send("GET", "/api/questions", token, null, 200);
        long latest = -1;
        for (JsonNode question : questions) {
            latest = Math.max(latest, question.get("id").asLong());
        }
        if (latest < 0) {
            throw new IllegalStateException("Kullanıcının sorusu yok");
        }
        return latest;
    }

    public void changeLocation(String token, String cityName, double latitude, double longitude) {
        send("PUT", "/api/me/location", token,
                Map.of("cityName", cityName, "latitude", latitude, "longitude", longitude), 200);
    }

    /** Bir bitki ekler ve kimliğini döndürür. */
    public long createPlant(String token, String name, int wateringIntervalDays, boolean outdoor, LocalDate lastWatered) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("wateringIntervalDays", wateringIntervalDays);
        body.put("outdoor", outdoor);
        body.put("lastWatered", lastWatered.toString());
        return send("POST", "/api/plants", token, body, 201).get("id").asLong();
    }

    private JsonNode send(String method, String path, String token, Object body, int expectedStatus) {
        HttpResponse<String> response = raw(method, path, token, body);
        if (response.statusCode() != expectedStatus) {
            throw new IllegalStateException(method + " " + path + " beklenen HTTP " + expectedStatus + ", gelen "
                    + response.statusCode() + ": " + response.body());
        }
        try {
            return response.body().isEmpty() ? JSON.nullNode() : JSON.readTree(response.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private HttpResponse<String> raw(String method, String path, String token, Object body) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(E2EConfig.BASE_URL + path))
                    .timeout(E2EConfig.TIMEOUT);
            if (body == null) {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                request.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
            }
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException("Uygulamaya ulaşılamadı (" + E2EConfig.BASE_URL + "); açık mı?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
