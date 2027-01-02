package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.notContaining;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScenarioGeneratorTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 2);

    private static String completion(String content) {
        return JSON.createObjectNode().set("choices", JSON.createArrayNode().add(JSON.createObjectNode()
                .set("message", JSON.createObjectNode().put("content", content)))).toString();
    }

    /** {@code count} çalıştırılabilir senaryo içeren LLM yanıtı. */
    private static String scenarios(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(i -> String.format(
                "{\"id\":\"S%02d\",\"title\":\"Senaryo %d\",\"category\":\"GUVENLIK\",\"steps\":[{\"actor\":\"USER\","
                        + "\"method\":\"GET\",\"path\":\"/api/plants/{otherPlantId}\",\"expectStatus\":404}]}", i, i))
                .collect(Collectors.joining(",", "{\"scenarios\":[", "]}"));
    }

    private static JsonNode generate() {
        AgentConfig config = AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", "test"));
        return new ScenarioGenerator(new LlmClient(config, Duration.ZERO)).generate("## REST API", 12, TODAY);
    }

    private static int count(JsonNode reply) {
        return reply.path("scenarios").size();
    }

    @Test
    void enoughScenariosNeedOnlyOneRequest() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(completion(scenarios(7)))));

        assertThat(count(generate())).isEqualTo(7);
        LLM.verify(1, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }

    @Test
    void tooFewScenariosAreRequestedAgainAndTheBetterReplyIsUsed() {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(notContaining("Ek istek"))
                .willReturn(okJson(completion(scenarios(2)))));
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek"))
                .willReturn(okJson(completion(scenarios(8)))));

        assertThat(count(generate())).isEqualTo(8);
        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("yalnızca 2 çalıştırılabilir senaryo")));
    }

    @Test
    void aWorseSecondReplyDoesNotReplaceTheFirst() {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(notContaining("Ek istek"))
                .willReturn(okJson(completion(scenarios(3)))));
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek"))
                .willReturn(okJson(completion("{\"scenarios\":[]}"))));

        assertThat(count(generate())).isEqualTo(3);
    }

    @Test
    void failedSecondRequestKeepsTheFirstReply() {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(notContaining("Ek istek"))
                .willReturn(okJson(completion(scenarios(4)))));
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek"))
                .willReturn(aResponse().withStatus(413)));

        assertThat(count(generate())).isEqualTo(4);
    }

    @Test
    void failedSecondRequestAfterAnEmptyReplyIsAnError() {
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(notContaining("Ek istek"))
                .willReturn(okJson(completion("{\"scenarios\":[]}"))));
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Ek istek"))
                .willReturn(aResponse().withStatus(413)));

        assertThatThrownBy(ScenarioGeneratorTest::generate).isInstanceOf(LlmException.class);
    }
}
