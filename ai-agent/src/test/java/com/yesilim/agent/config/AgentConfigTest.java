package com.yesilim.agent.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AgentConfigTest {

    @Test
    void usesLocalDefaultsWhenNothingIsSet() {
        AgentConfig config = AgentConfig.from(Map.of());

        assertThat(config.appBaseUrl()).isEqualTo("http://localhost:8080");
        assertThat(config.llmBaseUrl()).isEqualTo(AgentConfig.DEFAULT_LLM_BASE_URL);
        assertThat(config.llmModel()).isEqualTo(AgentConfig.DEFAULT_LLM_MODEL);
        assertThat(config.adminEmail()).isEqualTo("ai-yonetici@ornek.com");
        assertThat(config.fixedScenarios()).hasToString(Path.of("senaryolar", "sabit-senaryolar.json").toString());
        assertThat(config.requireLlm()).isFalse();
        assertThat(AgentConfig.from(Map.of("AGENT_FIXED_SCENARIOS", "", "AGENT_REQUIRE_LLM", "true")))
                .satisfies(c -> assertThat(c.fixedScenarios()).isNull())
                .satisfies(c -> assertThat(c.requireLlm()).isTrue());
        assertThat(config.docsPath()).isEqualTo(Path.of("../docs/MIMARI.md"));
        assertThat(config.maxScenarios()).isEqualTo(12);
        assertThat(config.llmAvailable()).isFalse();
    }

    @Test
    void readsEnvironmentAndTrimsTrailingSlashes() {
        AgentConfig config = AgentConfig.from(Map.of(
                "APP_BASE_URL", "http://localhost:8090/",
                "LLM_BASE_URL", "http://localhost:11434/v1/",
                "LLM_MODEL", " qwen2.5 ",
                "AGENT_MAX_SCENARIOS", "5",
                "AGENT_OUTPUT_DIR", "out"));

        assertThat(config.appBaseUrl()).isEqualTo("http://localhost:8090");
        assertThat(config.llmBaseUrl()).isEqualTo("http://localhost:11434/v1");
        assertThat(config.llmModel()).isEqualTo("qwen2.5");
        assertThat(config.maxScenarios()).isEqualTo(5);
        assertThat(config.outputDir()).isEqualTo(Path.of("out"));
    }

    @Test
    void llmIsAvailableWithKeyOrWhenServiceRunsOnThisComputer() {
        assertThat(AgentConfig.from(Map.of("LLM_API_KEY", "anahtar")).llmAvailable()).isTrue();
        assertThat(AgentConfig.from(Map.of("LLM_BASE_URL", "http://localhost:11434/v1")).llmAvailable()).isTrue();
        assertThat(AgentConfig.from(Map.of("LLM_BASE_URL", "http://127.0.0.1:11434/v1")).llmAvailable()).isTrue();
        assertThat(AgentConfig.from(Map.of("LLM_API_KEY", "  ")).llmAvailable()).isFalse();
    }

    @Test
    void neverPrintsTheApiKey() {
        AgentConfig config = AgentConfig.from(Map.of("LLM_API_KEY", "gizli-anahtar-123"));

        assertThat(config.toString()).doesNotContain("gizli-anahtar-123").contains("apiKey=tanımlı");
        assertThat(AgentConfig.from(Map.of()).toString()).contains("apiKey=yok");
    }
}
