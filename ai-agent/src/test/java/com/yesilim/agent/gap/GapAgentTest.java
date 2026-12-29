package com.yesilim.agent.gap;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GapAgentTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @TempDir
    Path dir;

    private GapReport run(Map<String, String> env, Path coverage) throws Exception {
        Map<String, String> values = new HashMap<>(Map.of(
                "LLM_BASE_URL", LLM.baseUrl() + "/v1", "AGENT_DOCS", GapFixtures.docs(dir).toString()));
        values.putAll(env);
        AgentConfig config = AgentConfig.from(values);
        Path reports = GapFixtures.reports(dir);
        GapConfig gaps = GapConfig.from(Map.of(
                "AGENT_COVERAGE", coverage.toString(),
                "AGENT_TEST_REPORTS", reports.resolve("unit") + "," + reports.resolve("it"),
                "AGENT_SOURCES", GapFixtures.sources(dir).toString(),
                "AGENT_MAX_GAPS", "3"));
        return new GapAgent(config, gaps, new LlmClient(config, Duration.ZERO)).run();
    }

    @Test
    void asksTheLlmAboutTheMostImportantGapsAndReportsItsSuggestions() throws Exception {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(GapAnalystTest.completion("""
                {"missingTests":[{"ref":"G01","priority":"YUKSEK","case":"Geçmiş tarih atlanır","technique":"SINIR_DEGER"}],
                 "summary":"Takvim."}"""))));

        GapReport report = run(Map.of("LLM_API_KEY", "test", "LLM_MODEL", "deneme-model"), GapFixtures.coverage(dir));

        assertThat(report.gaps()).extracting(CoverageGap::ref).containsExactly("G01", "G02", "G03");
        assertThat(report.testCount()).isEqualTo(4);
        assertThat(report.findings()).extracting(GapFinding::missingCase).containsExactly("Geçmiş tarih atlanır");
        assertThat(report.summary()).isEqualTo("Takvim.");
        assertThat(report.source()).isEqualTo("localhost · deneme-model");
        assertThat(report.note()).isEmpty();
    }

    @Test
    void withoutKeyListsGapsAndDoesNotCallTheLlm() throws Exception {
        GapReport report = run(Map.of("LLM_BASE_URL", "https://api.groq.com/openai/v1"), GapFixtures.coverage(dir));

        assertThat(report.gaps()).hasSize(3);
        assertThat(report.findings()).isEmpty();
        assertThat(report.source()).isEqualTo("LLM yok");
        assertThat(report.note()).contains("LLM_API_KEY tanımlı değil");
        LLM.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void llmFailureStillProducesTheCoverageList() throws Exception {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(401)));

        GapReport report = run(Map.of("LLM_API_KEY", "yanlis"), GapFixtures.coverage(dir));

        assertThat(report.gaps()).hasSize(3);
        assertThat(report.findings()).isEmpty();
        assertThat(report.note()).contains("LLM'den öneri alınamadı", "HTTP 401", "yalnızca kapsam raporundaki eksikler");
    }

    @Test
    void anAnswerThatIgnoresTheInstructionIsReportedNotSilentlyEmpty() throws Exception {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(GapAnalystTest.completion(
                "{\"gaps\":[{\"file\":\"CalendarService.java\"}],\"securityRules\":{}}"))));

        GapReport report = run(Map.of("LLM_API_KEY", "test"), GapFixtures.coverage(dir));

        assertThat(report.findings()).isEmpty();
        assertThat(report.source()).isEqualTo("LLM yok");
        assertThat(report.note()).contains("beklenen biçimde değil", "'missingTests' listesi yok", "gaps, securityRules");
    }

    @Test
    void fullyCoveredCodeNeedsNoLlm() throws Exception {
        GapReport report = run(Map.of("LLM_API_KEY", "test"),
                GapFixtures.write(dir.resolve("tam.xml"), GapFixtures.FULLY_COVERED));

        assertThat(report.headline()).isEqualTo("✅ Testsiz kalan iş mantığı yok");
        LLM.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void missingCoverageReportIsAnError() {
        assertThatThrownBy(() -> run(Map.of(), dir.resolve("yok.xml"))).isInstanceOf(NoSuchFileException.class);
    }
}
