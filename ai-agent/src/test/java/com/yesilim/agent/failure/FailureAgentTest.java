package com.yesilim.agent.failure;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

class FailureAgentTest {

    @RegisterExtension
    static final WireMockExtension LLM = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @TempDir
    Path dir;

    private FailureReport run(Map<String, String> env, Path evidence) {
        Map<String, String> values = new HashMap<>(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1"));
        values.putAll(env);
        AgentConfig config = AgentConfig.from(values);
        FailureConfig failures = FailureConfig.from(Map.of("AGENT_EVIDENCE", evidence.toString(),
                "AGENT_FAILED_STAGES", "Integration Test"));
        return new FailureAgent(config, failures, new LlmClient(config, Duration.ZERO),
                new SecretMasker(List.of(FailureFixtures.DB_PASSWORD))).run();
    }

    @Test
    void asksTheLlmAboutTheEvidenceAndReportsItsCauses() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(FailureFixtures.completion("""
                {"causes":[{"refs":["F02"],"category":"VERITABANI","confidence":"YUKSEK","title":"Tablo yok"}],
                 "summary":"Veritabanı."}"""))));

        FailureReport report = run(Map.of("LLM_API_KEY", "test", "LLM_MODEL", "deneme-model"),
                FailureFixtures.evidence(dir));

        assertThat(report.causes()).extracting(FailureCause::title).containsExactly("Tablo yok");
        assertThat(report.unexplained()).containsExactly("F01", "F03");
        assertThat(report.failedStages()).containsExactly("Integration Test");
        assertThat(report.source()).isEqualTo("localhost · deneme-model");
        assertThat(report.note()).isEmpty();
        assertThat(report.evidence().masked()).isEqualTo(2);
    }

    @Test
    void theCodeChangeFileFromTheEnvironmentReachesTheLlm() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(FailureFixtures.completion("{\"causes\":[]}"))));
        AgentConfig config = AgentConfig.from(Map.of("LLM_BASE_URL", LLM.baseUrl() + "/v1", "LLM_API_KEY", "test"));
        FailureConfig failures = FailureConfig.from(Map.of("AGENT_EVIDENCE", FailureFixtures.evidence(dir).toString(),
                "AGENT_CHANGES", FailureFixtures.changes(dir).toString()));

        FailureReport report = new FailureAgent(config, failures, new LlmClient(config, Duration.ZERO),
                new SecretMasker(List.of(FailureFixtures.DB_PASSWORD))).run();

        assertThat(report.evidence().changes().files()).hasSize(2);
        LLM.verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withRequestBody(containing("precipitationMm() > RAIN_THRESHOLD_MM")));
    }

    @Test
    void withoutAKeyListsTheEvidenceWithoutCallingTheLlm() {
        // Bu bilgisayardaki bir LLM (Ollama) anahtarsız kullanılabildiği için uzak bir adres verilir.
        FailureReport report = run(Map.of("LLM_BASE_URL", "https://llm.ornek.com/v1"), FailureFixtures.evidence(dir));

        assertThat(report.evidence().tests()).hasSize(3);
        assertThat(report.causes()).isEmpty();
        assertThat(report.note()).contains("LLM_API_KEY tanımlı değil");
        LLM.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void whenTheLlmFailsTheEvidenceIsStillReported() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(aResponse().withStatus(400).withBody("hatalı istek")));

        FailureReport report = run(Map.of("LLM_API_KEY", "test"), FailureFixtures.evidence(dir));

        assertThat(report.causes()).isEmpty();
        assertThat(report.evidence().tests()).hasSize(3);
        assertThat(report.source()).isEqualTo("LLM yok");
        assertThat(report.note()).startsWith("LLM'den yorum alınamadı (");
    }

    @Test
    void anAnswerThatIgnoresTheInstructionIsReportedNotSilentlyEmpty() {
        LLM.stubFor(post("/v1/chat/completions").willReturn(okJson(FailureFixtures.completion("{\"ozet\":\"testler\"}"))));

        FailureReport report = run(Map.of("LLM_API_KEY", "test"), FailureFixtures.evidence(dir));

        assertThat(report.causes()).isEmpty();
        assertThat(report.note()).contains("'causes' listesi yok", "gelen alanlar: ozet");
    }

    @Test
    void withoutEvidenceTheLlmIsNotAsked() {
        FailureReport report = run(Map.of("LLM_API_KEY", "test"), dir.resolve("bos"));

        assertThat(report.evidence().isEmpty()).isTrue();
        assertThat(report.headline()).startsWith("ℹ️");
        assertThat(report.note()).contains("kırılan aşamanın günlüğüne bakın");
        LLM.verify(0, anyRequestedFor(anyUrl()));
    }
}
