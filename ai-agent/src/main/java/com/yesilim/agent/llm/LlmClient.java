package com.yesilim.agent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.yesilim.agent.config.AgentConfig;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * OpenAI uyumlu sohbet API'si ({@code POST /chat/completions}) istemcisi. Groq, Ollama ve benzerleri aynı biçimi
 * kullandığı için sağlayıcı yalnızca adres ve model ayarıyla değişir.
 * <p>
 * Yanıtın JSON olması istenir ({@code response_format: json_object}) ve sıcaklık düşük tutulur: ajan yaratıcı metin değil,
 * makinenin okuyacağı yapılandırılmış çıktı bekler. Geçici hatalarda (429, 5xx, zaman aşımı) birkaç kez yeniden dener.
 */
public class LlmClient {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_ATTEMPTS = 3;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(90);
    private static final long MAX_WAIT_SECONDS = 30;

    private final AgentConfig config;
    private final Duration retryBackoff;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public LlmClient(AgentConfig config) {
        this(config, Duration.ofSeconds(3));
    }

    /**
     * @param retryBackoff yeniden denemeler arasındaki temel bekleme ({@link Duration#ZERO}: beklemeden, testlerde)
     */
    public LlmClient(AgentConfig config, Duration retryBackoff) {
        this.config = config;
        this.retryBackoff = retryBackoff;
    }

    /**
     * Sistem talimatı ve kullanıcı mesajıyla tek bir yanıt ister; yanıttaki JSON nesnesini döndürür.
     *
     * @throws LlmException servis ulaşılamazsa, hata verirse ya da yanıt JSON değilse
     */
    public JsonNode completeJson(String system, String user) {
        String body = requestBody(system, user);
        LlmException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                HttpResponse<String> response = http.send(request(body), HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status == 200) {
                    return JsonText.parseObject(content(response.body()));
                }
                last = new LlmException("LLM servisi HTTP " + status + " döndürdü" + reason(status));
                if (status != 429 && status < 500) {
                    throw last;
                }
                pause(response.headers().firstValue("retry-after").orElse(null), attempt);
            } catch (IOException e) {
                last = new LlmException("LLM servisine ulaşılamadı (" + e.getClass().getSimpleName() + ")", e);
                pause(null, attempt);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LlmException("LLM isteği yarıda kesildi", e);
            }
        }
        throw last;
    }

    private String requestBody(String system, String user) {
        ObjectNode root = JSON.createObjectNode();
        root.put("model", config.llmModel());
        root.put("temperature", 0.2);
        root.putObject("response_format").put("type", "json_object");
        ArrayNode messages = root.putArray("messages");
        messages.addObject().put("role", "system").put("content", system);
        messages.addObject().put("role", "user").put("content", user);
        return root.toString();
    }

    private HttpRequest request(String body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(config.llmBaseUrl() + "/chat/completions"))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (!config.llmApiKey().isBlank()) {
            request.header("Authorization", "Bearer " + config.llmApiKey());
        }
        return request.build();
    }

    private static String content(String responseBody) {
        try {
            JsonNode content = JSON.readTree(responseBody).path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) {
                throw new LlmException("LLM yanıtında içerik yok");
            }
            return content.asText();
        } catch (IOException e) {
            throw new LlmException("LLM yanıtı okunamadı", e);
        }
    }

    private static String reason(int status) {
        return switch (status) {
            case 401, 403 -> " (API anahtarı geçersiz ya da yetkisiz)";
            case 404 -> " (adres ya da model bulunamadı)";
            case 429 -> " (kullanım sınırı aşıldı)";
            default -> "";
        };
    }

    /** Yeniden denemeden önce bekler: servis {@code Retry-After} verdiyse o kadar (en çok 30 sn), yoksa giderek artan süre. */
    private void pause(String retryAfter, int attempt) {
        if (attempt == MAX_ATTEMPTS || retryBackoff.isZero()) {
            return;
        }
        Duration wait = retryBackoff.multipliedBy(attempt);
        if (retryAfter != null && retryAfter.matches("\\d+")) {
            wait = Duration.ofSeconds(Math.min(Long.parseLong(retryAfter), MAX_WAIT_SECONDS));
        }
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("LLM isteği yarıda kesildi", e);
        }
    }
}
