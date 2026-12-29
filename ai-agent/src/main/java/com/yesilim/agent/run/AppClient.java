package com.yesilim.agent.run;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Sınanan uygulamaya HTTP isteği gönderir. Adres her zaman ayardaki uygulama adresidir; senaryo başka sunucuya gidemez. */
public class AppClient {

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public AppClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public AppResponse send(String method, String path, String token, String jsonBody) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(15));
        if (jsonBody == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(jsonBody));
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        long start = System.nanoTime();
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new AppResponse(response.statusCode(), response.headers().firstValue("content-type").orElse(""),
                    response.body(), Duration.ofNanos(System.nanoTime() - start).toMillis());
        } catch (IOException e) {
            throw new AppUnavailableException("Uygulamaya ulaşılamadı (" + baseUrl + "): " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AppUnavailableException("İstek yarıda kesildi", e);
        }
    }
}
