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
import java.util.regex.Pattern;

/**
 * OpenAI uyumlu sohbet API'si ({@code POST /chat/completions}) istemcisi. Groq, Ollama ve benzerleri aynı biçimi
 * kullandığı için sağlayıcı yalnızca adres ve model ayarıyla değişir.
 * <p>
 * Yanıtın JSON olması istenir ({@code response_format: json_object}) ve sıcaklık düşük tutulur: ajan yaratıcı metin değil,
 * makinenin okuyacağı yapılandırılmış çıktı bekler. Geçici hatalarda (429, 5xx, zaman aşımı) ve model geçerli JSON
 * üretemediğinde (Groq: HTTP 400 {@code json_validate_failed}) birkaç kez yeniden dener.
 */
public class LlmClient {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_ATTEMPTS = 4;
    /**
     * Kullanım sınırında ({@code 429}) bekleme, temel beklemenin bu katı kadar artar (3 sn → 30, 60, 60 sn). Ücretsiz
     * katmanların dakikalık token sınırı bir dakikada sıfırlanır; servisin {@code Retry-After} değeri bundan kısa
     * olabiliyor ve birkaç saniyelik yeniden denemeler CI'da hepsi yine sınıra takıldı.
     */
    static final int RATE_LIMIT_FACTOR = 10;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(90);
    private static final long MAX_WAIT_SECONDS = 60;
    private static final String INVALID_JSON = "json_validate_failed";
    private static final Pattern ERROR_CODE = Pattern.compile("[a-z0-9_]{1,40}");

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
                String code = errorCode(response.body());
                last = new LlmException("LLM servisi HTTP " + status + " döndürdü" + reason(status, code));
                if (!retryable(status, code)) {
                    throw last;
                }
                pause(response.headers().firstValue("retry-after").orElse(null), attempt, status == 429);
            } catch (IOException e) {
                last = new LlmException("LLM servisine ulaşılamadı (" + e.getClass().getSimpleName() + ")", e);
                pause(null, attempt, false);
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

    private static boolean retryable(int status, String code) {
        return status == 429 || status >= 500 || status == 400 && INVALID_JSON.equals(code);
    }

    /**
     * Hata yanıtındaki makine kodu (ör. {@code json_validate_failed}). Yalnızca kısa, küçük harfli bir kod alınır; hata
     * metninin kendisi mesaja konmaz, çünkü servis gönderilen değerleri (anahtar dahil) geri yansıtabilir.
     */
    static String errorCode(String body) {
        try {
            JsonNode code = JSON.readTree(body == null ? "" : body).path("error").path("code");
            return code.isTextual() && ERROR_CODE.matcher(code.asText()).matches() ? code.asText() : "";
        } catch (IOException e) {
            return "";
        }
    }

    private static String reason(int status, String code) {
        if (INVALID_JSON.equals(code)) {
            return " (model geçerli JSON üretemedi)";
        }
        return switch (status) {
            case 401, 403 -> " (API anahtarı geçersiz ya da yetkisiz)";
            case 404 -> " (adres ya da model bulunamadı)";
            case 429 -> " (kullanım sınırı aşıldı)";
            default -> code.isEmpty() ? "" : " (" + code + ")";
        };
    }

    /**
     * Yeniden denemeden önce bekler: giderek artan süre, kullanım sınırında {@link #RATE_LIMIT_FACTOR} katı; servis daha
     * uzun bir {@code Retry-After} verdiyse o kadar. Her durumda en çok 60 sn.
     */
    private void pause(String retryAfter, int attempt, boolean rateLimited) {
        if (attempt == MAX_ATTEMPTS || retryBackoff.isZero()) {
            return;
        }
        Duration wait = waitBefore(retryBackoff, attempt, rateLimited, retryAfter);
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("LLM isteği yarıda kesildi", e);
        }
    }

    static Duration waitBefore(Duration backoff, int attempt, boolean rateLimited, String retryAfter) {
        Duration wait = backoff.multipliedBy((long) attempt * (rateLimited ? RATE_LIMIT_FACTOR : 1));
        if (retryAfter != null && retryAfter.matches("\\d+")) {
            Duration asked = Duration.ofSeconds(Math.min(Long.parseLong(retryAfter), MAX_WAIT_SECONDS));
            wait = asked.compareTo(wait) > 0 ? asked : wait;
        }
        Duration max = Duration.ofSeconds(MAX_WAIT_SECONDS);
        return wait.compareTo(max) > 0 ? max : wait;
    }
}
