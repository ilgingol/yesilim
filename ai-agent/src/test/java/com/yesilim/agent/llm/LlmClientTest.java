package com.yesilim.agent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.yesilim.agent.config.AgentConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.time.Duration;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LlmClientTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final String KEY = "test-anahtari-abc";
    private static final ObjectMapper JSON = new ObjectMapper();

    private static LlmClient client(String key) {
        return new LlmClient(AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", key,
                "LLM_MODEL", "test-modeli")), Duration.ZERO);
    }

    static String completion(String content) {
        return JSON.createObjectNode().set("choices", JSON.createArrayNode().add(
                JSON.createObjectNode().set("message", JSON.createObjectNode().put("role", "assistant")
                        .put("content", content)))).toString();
    }

    @Test
    void sendsOpenAiCompatibleRequestAndReadsJsonFromTheAnswer() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(completion("```json\n{\"ok\": true}\n```"))));

        JsonNode answer = client(KEY).completeJson("sistem talimatı", "kullanıcı mesajı");

        assertThat(answer.path("ok").asBoolean()).isTrue();
        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withHeader("Authorization", equalTo("Bearer " + KEY))
                .withRequestBody(matchingJsonPath("$.model", equalTo("test-modeli")))
                .withRequestBody(matchingJsonPath("$.response_format.type", equalTo("json_object")))
                .withRequestBody(equalToJson("{\"messages\":[{\"role\":\"system\",\"content\":\"sistem talimatı\"},"
                        + "{\"role\":\"user\",\"content\":\"kullanıcı mesajı\"}]}", true, true)));
    }

    @Test
    void localServiceWithoutKeyGetsNoAuthorizationHeader() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(completion("{}"))));

        client("").completeJson("s", "u");

        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions")).withoutHeader("Authorization"));
    }

    @Test
    void rejectedKeyFailsAtOnceWithoutRevealingIt() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(401).withBody("{\"error\":\"" + KEY + "\"}")));

        assertThatThrownBy(() -> client(KEY).completeJson("s", "u"))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("HTTP 401").hasMessageContaining("API anahtarı")
                .hasMessageNotContaining(KEY);
        LLM.verify(1, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void retriesWhenRateLimited() {
        LLM.stubFor(post("/v1/chat/completions").inScenario("sınır").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(429)).willSetStateTo("ikinci"));
        LLM.stubFor(post("/v1/chat/completions").inScenario("sınır").whenScenarioStateIs("ikinci")
                .willReturn(okJson(completion("{\"deneme\": 2}"))));

        assertThat(client(KEY).completeJson("s", "u").path("deneme").asInt()).isEqualTo(2);
        LLM.verify(2, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void retriesWhenModelProducedInvalidJson() {
        String invalid = "{\"error\":{\"message\":\"Failed to validate JSON\",\"code\":\"json_validate_failed\"}}";
        LLM.stubFor(post("/v1/chat/completions").inScenario("json").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(400).withBody(invalid)).willSetStateTo("ikinci"));
        LLM.stubFor(post("/v1/chat/completions").inScenario("json").whenScenarioStateIs("ikinci")
                .willReturn(okJson(completion("{\"deneme\": 2}"))));

        assertThat(client(KEY).completeJson("s", "u").path("deneme").asInt()).isEqualTo(2);
        LLM.verify(2, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void otherBadRequestFailsAtOnceWithItsCodeButNotItsText() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(400)
                .withBody("{\"error\":{\"message\":\"" + KEY + "\",\"code\":\"context_length_exceeded\"}}")));

        assertThatThrownBy(() -> client(KEY).completeJson("s", "u"))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("HTTP 400").hasMessageContaining("context_length_exceeded")
                .hasMessageNotContaining(KEY);
        LLM.verify(1, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void errorCodeIsTakenOnlyWhenShortAndPlain() {
        assertThat(LlmClient.errorCode("{\"error\":{\"code\":\"json_validate_failed\"}}")).isEqualTo("json_validate_failed");
        assertThat(LlmClient.errorCode("{\"error\":{\"code\":\"Bir Metin <script>\"}}")).isEmpty();
        assertThat(LlmClient.errorCode("{\"error\":\"düz metin\"}")).isEmpty();
        assertThat(LlmClient.errorCode("json değil")).isEmpty();
        assertThat(LlmClient.errorCode(null)).isEmpty();
    }

    @Test
    void givesUpAfterFourServerErrors() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(503)));

        assertThatThrownBy(() -> client(KEY).completeJson("s", "u")).isInstanceOf(LlmException.class).hasMessageContaining("503");
        LLM.verify(4, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void rateLimitWaitsLongEnoughForAPerMinuteLimitToReset() {
        Duration base = Duration.ofSeconds(3);

        assertThat(LlmClient.waitBefore(base, 1, true, null)).hasSeconds(30);
        assertThat(LlmClient.waitBefore(base, 2, true, null)).hasSeconds(60);
        assertThat(LlmClient.waitBefore(base, 3, true, "5")).hasSeconds(60);
        assertThat(LlmClient.waitBefore(base, 1, true, "45")).hasSeconds(45);
        assertThat(LlmClient.waitBefore(base, 1, false, null)).hasSeconds(3);
        assertThat(LlmClient.waitBefore(base, 1, false, "600")).hasSeconds(60);
        assertThat(LlmClient.waitBefore(base, 2, false, "tarih")).hasSeconds(6);
    }

    @Test
    void answerWithoutContentOrInvalidBodyIsAnError() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson("{\"choices\":[]}")));
        assertThatThrownBy(() -> client(KEY).completeJson("s", "u")).hasMessageContaining("içerik yok");

        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(200).withBody("<html>")));
        assertThatThrownBy(() -> client(KEY).completeJson("s", "u")).hasMessageContaining("okunamadı");
    }

    @Test
    void unreachableServiceIsAnError() {
        LlmClient client = new LlmClient(AgentConfig.from(Map.of("LLM_BASE_URL", "http://localhost:1/v1")), Duration.ZERO);

        assertThatThrownBy(() -> client.completeJson("s", "u"))
                .isInstanceOf(LlmException.class).hasMessageContaining("ulaşılamadı");
    }
}
