package com.yesilim.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.report.AgentReport;
import com.yesilim.agent.report.Verdict;
import com.yesilim.agent.run.FakeApp;
import com.yesilim.agent.scenario.ScenarioParser;
import com.yesilim.agent.scenario.ScenarioSet;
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

    private static final String FIXED = """
            {"scenarios":[{"id":"R01","title":"Sabit: başkasının bitkisi","category":"GUVENLIK",
             "steps":[{"actor":"USER","method":"GET","path":"/api/plants/{otherPlantId}","expectStatus":404}]}]}""";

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
                "AGENT_OUTPUT_DIR", output.toString(),
                "AGENT_FIXED_SCENARIOS", ""));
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
        // Tek çalıştırılabilir senaryo (en az 6 istenir): üretim bir kez yinelenir. Bütün sonuçlar beklendiği gibi
        // olduğundan yorumlatma isteği gitmez.
        LLM.verify(2, postRequestedFor(urlEqualTo("/v1/chat/completions")));
        assertThat(report.notes()).singleElement().asString().contains("yalnızca 1 çalıştırılabilir senaryo");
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
    void analysisThatIgnoresTheInstructionIsANoteAndDoesNotChangeTheVerdict() {
        llmGenerates(SCENARIOS);
        LLM.stubFor(post("/v1/chat/completions").withRequestBody(containing("Beklenmeyen sonuçlar")).atPriority(1)
                .willReturn(okJson(completion("{\"ozet\":\"senaryolar çalıştı\"}"))));
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(400)));

        AgentReport report = run(config(Map.of()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.analysis().reviews()).isEmpty();
        assertThat(report.notes()).anySatisfy(note -> assertThat(note).contains("yorumlatılamadı", "'reviews' listesi yok"));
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
        assertThat(report.notes()).anySatisfy(note -> assertThat(note).contains("yorumlatılamadı").contains("HTTP 500"));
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
    void replyWithoutUsableScenarioIsIncompleteWhenLlmIsRequired() throws Exception {
        llmGenerates("{\"scenarios\":[{\"id\":\"S01\",\"steps\":[{\"actor\":\"USER\",\"method\":\"GET\","
                + "\"path\":\"http://kotu.com\",\"expectStatus\":200}]}]}");
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(404)));

        AgentReport report = run(config(with(fixedFile(), "AGENT_REQUIRE_LLM", "true")), null);

        assertThat(report.verdict()).isEqualTo(Verdict.INCOMPLETE);
        assertThat(report.results()).extracting(r -> r.scenario().id()).containsExactly("R01");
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

    private Map<String, String> fixedFile() throws Exception {
        return Map.of("AGENT_FIXED_SCENARIOS", Files.writeString(output.resolve("sabit.json"), FIXED).toString());
    }

    private Map<String, String> with(Map<String, String> first, String key, String value) {
        Map<String, String> all = new HashMap<>(first);
        all.put(key, value);
        return all;
    }

    @Test
    void runsFixedScenariosTogetherWithGeneratedOnes() throws Exception {
        llmGenerates(SCENARIOS);
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(404)));

        AgentReport report = run(config(fixedFile()), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.results()).extracting(r -> r.scenario().id()).containsExactly("R01", "S01");
        assertThat(report.source()).isEqualTo("localhost · " + AgentConfig.DEFAULT_LLM_MODEL + " + 1 sabit senaryo");
        assertThat(report.notes()).singleElement().asString().contains("en az 6 istendi");
    }

    @Test
    void withoutLlmFixedScenariosStillTestTheApplication() throws Exception {
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(404)));

        AgentReport report = run(config(with(fixedFile(), "LLM_BASE_URL", AgentConfig.DEFAULT_LLM_BASE_URL)), null);

        assertThat(report.verdict()).isEqualTo(Verdict.PASSED);
        assertThat(report.results()).singleElement().extracting(r -> r.scenario().id()).isEqualTo("R01");
        assertThat(report.source()).isEqualTo("LLM yok + 1 sabit senaryo");
        assertThat(report.notes()).singleElement().asString().contains("LLM_API_KEY").contains("yalnızca sabit");
    }

    @Test
    void whereLlmIsRequiredMissingLlmStopsThePipelineAfterRunningFixedScenarios() throws Exception {
        APP.stubFor(get("/api/plants/42").willReturn(FakeApp.problem(404)));
        Map<String, String> values = with(with(fixedFile(), "LLM_BASE_URL", AgentConfig.DEFAULT_LLM_BASE_URL),
                "AGENT_REQUIRE_LLM", "true");

        AgentReport report = run(config(values), null);

        assertThat(report.verdict()).isEqualTo(Verdict.INCOMPLETE);
        assertThat(report.verdict().exitCode()).isEqualTo(3);
        assertThat(report.reason()).contains("LLM zorunlu").contains("LLM_API_KEY");
        assertThat(report.results()).hasSize(1);
    }

    @Test
    void whereLlmIsRequiredAndLlmFailsWithoutFixedScenariosNothingIsTested() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(503)));

        AgentReport report = run(config(Map.of("AGENT_REQUIRE_LLM", "true")), null);

        assertThat(report.verdict()).isEqualTo(Verdict.INCOMPLETE);
        assertThat(report.reason()).contains("HTTP 503");
        APP.verify(0, postRequestedFor(urlEqualTo("/api/auth/register")));
    }

    @Test
    void criticalFindingOutweighsMissingLlm() throws Exception {
        APP.stubFor(get("/api/plants/42").willReturn(okJson("{\"id\":42}")));
        Map<String, String> values = with(with(fixedFile(), "LLM_BASE_URL", AgentConfig.DEFAULT_LLM_BASE_URL),
                "AGENT_REQUIRE_LLM", "true");

        AgentReport report = run(config(values), null);

        assertThat(report.verdict()).isEqualTo(Verdict.FAILED);
        assertThat(report.reason()).isEmpty();
    }

    @Test
    void committedFixedScenariosAreAllRunnable() throws Exception {
        Path committed = Path.of(AgentConfig.DEFAULT_FIXED_SCENARIOS);

        ScenarioSet set = ScenarioParser.parse(JSON.readTree(committed.toFile()),
                ScenarioAgent.MAX_FIXED_SCENARIOS);

        assertThat(set.rejected()).isEmpty();
        assertThat(set.accepted()).hasSizeGreaterThanOrEqualTo(8)
                .allSatisfy(s -> assertThat(s.id()).startsWith("R"))
                .extracting(s -> s.id()).doesNotHaveDuplicates();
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
