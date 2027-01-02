package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FailureConfigTest {

    @Test
    void defaultsPointAtTheLocalReportFoldersAndTheAppLog() {
        FailureConfig config = FailureConfig.from(Map.of());

        assertThat(config.evidence()).containsExactly(Path.of("../backend/target/surefire-reports"),
                Path.of("../backend/target/failsafe-reports"), Path.of("../e2e-tests/target/surefire-reports"),
                Path.of("../frontend/test-results"), Path.of("../backend/app.log"));
        assertThat(config.failedStages()).isEmpty();
        assertThat(config.changes()).as("yerelde kod değişikliği verilmez").isNull();
    }

    @Test
    void readsTheCodeChangeFileFromTheEnvironment() {
        assertThat(FailureConfig.from(Map.of("AGENT_CHANGES", " ../kanit/degisiklik.diff ")).changes())
                .isEqualTo(Path.of("../kanit/degisiklik.diff"));
        assertThat(FailureConfig.from(Map.of("AGENT_CHANGES", " ")).changes()).isNull();
    }

    @Test
    void readsEvidenceAndFailedStagesFromTheEnvironment() {
        FailureConfig config = FailureConfig.from(Map.of(
                "AGENT_EVIDENCE", " ../kanit , ,ek.log", "AGENT_FAILED_STAGES", "Unit Test, E2E Test (Selenium),"));

        assertThat(config.evidence()).containsExactly(Path.of("../kanit"), Path.of("ek.log"));
        assertThat(config.failedStages()).containsExactly("Unit Test", "E2E Test (Selenium)");
    }

    @Test
    void blankEvidenceFallsBackToTheDefault() {
        assertThat(FailureConfig.from(Map.of("AGENT_EVIDENCE", "  ")).evidence()).hasSize(5);
    }
}
