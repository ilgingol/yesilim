package com.yesilim.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.report.AgentReport;
import com.yesilim.agent.report.Verdict;
import com.yesilim.agent.run.FakeApp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

class ScenarioAgentTest {

    @RegisterExtension
    static final WireMockExtension APP = FakeApp.extension();

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T09:00:00Z"), ZoneId.of("Europe/Istanbul"));
    private static final String SCENARIOS = """
            {"scenarios":[{"id":"S01","title":"Başkasının bitkisi","category":"GUVENLIK","rationale":"Veri yalıtımı",
             "steps":[{"actor":"USER","method":"GET","path":"/api/plants/{otherPlantId}","body":null,"expectStatus":404}]},
             {"id":"S02","title":"Dışarı çıkan yol","category":"GUVENLIK",
             "steps":[{"actor":"USER","method":"GET","path":"/actuator/env","expectStatus":403}]}]}""";

    @TempDir
    Path output;

    @BeforeEach
    void fakeApplication() {
        FakeApp.stubAccounts(APP);
    }

    private AgentConfig config(Map<String, String> extra) {
        Map<String, String> values = new HashMap<>(Map.of(
                "APP_BASE_URL", APP.baseUrl(),
                "LLM_BASE_URL", LLM.baseUrl() + "/v1",
                "AGENT_OUTPUT_DIR", output.toString()));
        values.putAll(extra);
        return AgentConfig.from(values);
    }

    private AgentReport run(AgentConfig config, Path replay) {
        return new ScenarioAgent(config, new LlmClient(config, Duration.ZERO), CLOCK).run(replay);
    }

    private static String completion(String content) {
        return JSON.createObjectNode().set("choices", JSON.createArrayNode().add(JSON.createObjectNode()
                .set("message", JSON.createObjectNode().put("content", content)))).toString();
    }

    private static void llmGenerates(String scenarios) {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(completion(scenarios))));
    }

    @Test
    void passesWhenEveryInvariantHoldsAndSavesScenariosForReplay() throws Exception {
        llmGenerates(SCENARIOS);
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(404)));

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.results()).hasSize(1);
        assertThat(report.rejected()).singleElement().asString().startsWith("S02");
        assertThat(report.source()).isEqualTo("localhost · " + AgentConfig.DEFAULT_LLM_MODEL);
        assertThat(report.startedAt()).hasToString("2026-12-24T12:00");
        assertThat(Files.readString(output.resolve(ScenarioAgent.SCENARIO_FILE))).contains("Başkasının bitkisi");
        // Bütün sonuçlar beklendiği gibi: yorumlatacak bir şey yok, LLM'e ikinci istek gitmez
        LLM.verify(1, postRequestedFor(urlEqualTo("/v1/chat/completions")));
        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("REST API")).withRequestBody(containing("2026-12-24")));
    }

    @Test
    void failsOnCriticalFindingAndAsksLlmToReviewTheDeviation() {
        llmGenerates(SCENARIOS);
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Beklenmeyen sonuçlar")).atPriority(1)
                .willReturn(okJson(completion("{\"reviews\":[{\"ref\":\"S01#1\",\"verdict\":\"OLASI_HATA\","
                        + "\"explanation\":\"Başkasının bitkisi 404 olmalı\"}],\"summary\":\"Veri yalıtımı bozuk\"}"))));
        APP.stubFor(get("/api/plants/42").willReturn(okJson("{\"id\":42}")));

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.FAILED);
        assertThat(report.verdict().exitCode()).isEqualTo(1);
        assertThat(report.analysis().summary()).isEqualTo("Veri yalıtımı bozuk");
        assertThat(report.analysis().byRef().get("S01#1").verdict()).isEqualTo("OLASI_HATA");
    }

    @Test
    void unknownVerdictFromLlmBecomesUncertain() {
        llmGenerates(SCENARIOS);
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Beklenmeyen sonuçlar")).atPriority(1)
                .willReturn(okJson(completion("{\"reviews\":[{\"ref\":\"S01#1\",\"verdict\":\"KESIN_HATA\"}]}"))));
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(400)));

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.analysis().byRef().get("S01#1").verdict()).isEqualTo("BELIRSIZ");
    }

    @Test
    void reviewFailureIsANoteNotAFailure() {
        llmGenerates(SCENARIOS);
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Beklenmeyen sonuçlar")).atPriority(1)
                .willReturn(aResponse().withStatus(500)));
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(400)));

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.notes()).singleElement().asString().contains("yorumlatılamadı").contains("HTTP 500");
    }

    @Test
    void isSkippedWithoutApiKeyAndDoesNotTouchTheApplication() {
        AgentReport report = run(config(Map.of("LLM_BASE_URL", AgentConfig.DEFAULT_LLM_BASE_URL)), null);

        assertThat(report.verdict()).isEqualTo(Verdict.SKIPPED);
        assertThat(report.verdict().exitCode()).isZero();
        assertThat(report.reason()).contains("LLM_API_KEY");
        APP.verify(0, postRequestedFor(urlEqualTo("/api/auth/register")));
    }

    @Test
    void isSkippedWhenLlmRejectsTheKey() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(401)));

        AgentReport report = run(config(Map.of("LLM_API_KEY", "yanlis")), null);

        assertThat(report.verdict()).isEqualTo(Verdict.SKIPPED);
        assertThat(report.reason()).contains("HTTP 401").doesNotContain("yanlis");
    }

    @Test
    void isSkippedWhenNoScenarioCanBeRun() {
        llmGenerates("{\"scenarios\":[{\"id\":\"S01\",\"steps\":[{\"actor\":\"USER\",\"method\":\"GET\","
                + "\"path\":\"http://kotu.com\",\"expectStatus\":200}]}]}");

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.SKIPPED);
        assertThat(report.rejected()).hasSize(1);
    }

    @Test
    void reportsEnvironmentErrorWhenApplicationIsDown() {
        llmGenerates(SCENARIOS);

        AgentReport report = run(config(Map.of("APP_BASE_URL", "http://localhost:1")), null);

        assertThat(report.verdict()).isEqualTo(Verdict.ERROR);
        assertThat(report.verdict().exitCode()).isEqualTo(2);
        assertThat(report.reason()).contains("ulaşılamadı");
    }

    @Test
    void replaysSavedScenariosWithoutAnyLlm() throws Exception {
        Path saved = Files.writeString(output.resolve("eski.json"), SCENARIOS);
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(400)));

        AgentReport report = run(config(Map.of("LLM_BASE_URL", AgentConfig.DEFAULT_LLM_BASE_URL)), saved);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.source()).isEqualTo("dosya: eski.json");
        assertThat(report.results()).hasSize(1);
        assertThat(report.analysis().reviews()).isEmpty();
        LLM.verify(0, postRequestedFor(urlEqualTo("/v1/chat/completions")));
    }
}
