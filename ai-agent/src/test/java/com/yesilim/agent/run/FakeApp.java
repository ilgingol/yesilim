package com.yesilim.agent.run;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

/**
 * Testlerde uygulamanın yerine geçen sahte sunucu. Kayıt, giriş, rol değiştirme ve bitki ekleme her zaman başarılıdır;
 * giriş token'ı e-postadan üretilir ({@code tok-<e-posta>}), böylece hangi isteği hangi hesabın attığı doğrulanabilir.
 */
public final class FakeApp {

    public static final long USER_ID = 7;
    public static final long PLANT_ID = 42;

    private FakeApp() {
    }

    public static WireMockExtension extension() {
        return WireMockExtension.newInstance().options(wireMockConfig().dynamicPort().globalTemplating(true)).build();
    }

    public static void stubAccounts(WireMockExtension app) {
        app.stubFor(post("/api/auth/register").willReturn(aResponse().withStatus(201)));
        app.stubFor(post("/api/auth/login").willReturn(
                okJson("{\"accessToken\":\"tok-{{jsonPath request.body '$.email'}}\"}")));
        app.stubFor(get("/api/auth/me").willReturn(okJson("{\"id\":" + USER_ID + "}")));
        app.stubFor(put(urlPathMatching("/api/admin/users/\\d+/role")).willReturn(okJson("{}")));
        app.stubFor(post("/api/plants").willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json").withBody("{\"id\":" + PLANT_ID + "}")));
    }

    public static ResponseDefinitionBuilder problem(int status) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/problem+json")
                .withBody("{\"title\":\"Hata\",\"status\":" + status + "}");
    }
}
