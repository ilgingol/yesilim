package com.yesilim.agent.run;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.agent.scenario.Actor;

import java.io.IOException;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Senaryoların hazır ortamı: her senaryo için yeni iki kullanıcı (her birinin bir bitkisi) ve bütün senaryoların
 * paylaştığı bir bahçıvan ile yönetici. Hesaplar API üzerinden, uygulamanın normal kayıt akışıyla açılır.
 */
public class TestAccounts {

    /** Ajanın oluşturduğu test hesaplarının şifresi (gerçek bir hesaba ait değildir). */
    public static final String PASSWORD = "Ai-ajan-test-2026";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final AppClient app;
    private final String adminEmail;
    private String gardenerToken;
    private String adminToken;

    public TestAccounts(AppClient app, String adminEmail) {
        this.app = app;
        this.adminEmail = adminEmail;
    }

    /**
     * Bahçıvan ve yönetici hesaplarını bir kez hazırlar. Yönetici adresi uygulamanın {@code YESILIM_ADMIN_EMAILS}
     * ayarında olmalıdır; değilse ya da hesap başka bir şifreyle açılmışsa ne yapılacağını söyleyen bir hata verilir.
     */
    public void prepareShared() {
        adminToken = ensureAccount(adminEmail, "AI Ajan Yönetici");
        String gardenerEmail = uniqueEmail("bahcivan");
        gardenerToken = register(gardenerEmail, "AI Ajan Bahçıvan");
        long gardenerId = json(call("GET", "/api/auth/me", gardenerToken, null, 200)).path("id").asLong();
        int status = app.send("PUT", "/api/admin/users/" + gardenerId + "/role", adminToken, "{\"role\":\"GARDENER\"}")
                .status();
        if (status == 403) {
            throw new AppUnavailableException(adminEmail + " uygulamada yönetici değil; bu adresi uygulamanın "
                    + "YESILIM_ADMIN_EMAILS ayarına ekleyin");
        }
        if (status != 200) {
            throw new AppUnavailableException("Bahçıvan hesabı hazırlanamadı (HTTP " + status + ")");
        }
    }

    /** Bir senaryo için yeni kullanıcılar ve bitkiler oluşturur. */
    public ScenarioContext freshContext() {
        if (adminToken == null) {
            throw new IllegalStateException("Önce prepareShared çağrılmalı");
        }
        Person me = person("kullanici", "Deniz Ajan");
        Person other = person("diger", "Ece Ajan");
        Map<Actor, String> tokens = new EnumMap<>(Actor.class);
        tokens.put(Actor.USER, me.token());
        tokens.put(Actor.OTHER, other.token());
        tokens.put(Actor.GARDENER, gardenerToken);
        tokens.put(Actor.ADMIN, adminToken);
        return new ScenarioContext(tokens, me.userId(), me.plantId(), me.email(), other.userId(), other.plantId(), other.email());
    }

    private Person person(String prefix, String name) {
        String email = uniqueEmail(prefix);
        String token = register(email, name);
        long userId = json(call("GET", "/api/auth/me", token, null, 200)).path("id").asLong();
        String plant = "{\"name\":\"Ajan bitkisi\",\"wateringIntervalDays\":3,\"outdoor\":false,\"lastWatered\":\""
                + LocalDate.now() + "\"}";
        long plantId = json(call("POST", "/api/plants", token, plant, 201)).path("id").asLong();
        return new Person(email, token, userId, plantId);
    }

    private String register(String email, String name) {
        call("POST", "/api/auth/register", null, credentials(email, name), 201);
        return login(email);
    }

    private String ensureAccount(String email, String name) {
        int status = app.send("POST", "/api/auth/register", null, credentials(email, name)).status();
        if (status != 201 && status != 409) {
            throw new AppUnavailableException("Yönetici hesabı hazırlanamadı (HTTP " + status + ")");
        }
        AppResponse response = app.send("POST", "/api/auth/login", null, loginBody(email));
        if (response.status() == 401) {
            // Aynı veritabanını kullanan başka bir test (ör. E2E) bu adresi kendi şifresiyle açmış
            throw new AppUnavailableException(email + " uygulamada başka bir şifreyle kayıtlı; ajana kendine ait bir "
                    + "yönetici adresi verin (AGENT_ADMIN_EMAIL) ve uygulamanın YESILIM_ADMIN_EMAILS ayarına ekleyin");
        }
        if (response.status() != 200) {
            throw new AppUnavailableException("Yönetici girişi yapılamadı (HTTP " + response.status() + ")");
        }
        return json(response).path("accessToken").asText();
    }

    private String login(String email) {
        return json(call("POST", "/api/auth/login", null, loginBody(email), 200)).path("accessToken").asText();
    }

    private static String loginBody(String email) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private AppResponse call(String method, String path, String token, String body, int expected) {
        AppResponse response = app.send(method, path, token, body);
        if (response.status() != expected) {
            throw new AppUnavailableException("Test ortamı hazırlanamadı: " + method + " " + path + " → HTTP "
                    + response.status() + " (beklenen " + expected + ")");
        }
        return response;
    }

    private static String credentials(String email, String name) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"" + name + "\"}";
    }

    private static JsonNode json(AppResponse response) {
        try {
            return JSON.readTree(response.body());
        } catch (IOException e) {
            throw new AppUnavailableException("Uygulamanın yanıtı JSON değil", e);
        }
    }

    private static String uniqueEmail(String prefix) {
        return "ai-" + prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ornek.com";
    }

    private record Person(String email, String token, long userId, long plantId) {
    }
}
