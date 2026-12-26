package com.yesilim.agent.gap;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GapConfigTest {

    @Test
    void defaultsPointToTheBackendReportsOfALocalBuild() {
        GapConfig config = GapConfig.from(Map.of());

        assertThat(config.coverageXml()).isEqualTo(Path.of("../backend/target/site/jacoco-merged/jacoco.xml"));
        assertThat(config.testReports())
                .containsExactly(Path.of("../backend/target/surefire-reports"), Path.of("../backend/target/failsafe-reports"));
        assertThat(config.sourceRoot()).isEqualTo(Path.of("../backend/src/main/java"));
        assertThat(config.maxGaps()).isEqualTo(8);
    }

    @Test
    void everyInputCanBeOverriddenAndBlankValuesFallBack() {
        GapConfig config = GapConfig.from(Map.of(
                "AGENT_COVERAGE", "k.xml", "AGENT_TEST_REPORTS", " a , ,b ", "AGENT_SOURCES", "src", "AGENT_MAX_GAPS", " "));

        assertThat(config.coverageXml()).isEqualTo(Path.of("k.xml"));
        assertThat(config.testReports()).containsExactly(Path.of("a"), Path.of("b"));
        assertThat(config.sourceRoot()).isEqualTo(Path.of("src"));
        assertThat(config.maxGaps()).isEqualTo(8);
    }

    @Test
    void readsFromTheEnvironment() {
        assertThat(GapConfig.fromEnvironment().maxGaps()).isPositive();
    }
}
