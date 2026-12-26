package com.yesilim.agent;

import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.failure.FailureConfig;
import com.yesilim.agent.gap.GapConfig;
import com.yesilim.agent.gap.GapFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AgentMainTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream console = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(console, true, StandardCharsets.UTF_8);

    private AgentConfig config() {
        return AgentConfig.from(Map.of("AGENT_OUTPUT_DIR", dir.resolve("cikti").toString(), "AGENT_FIXED_SCENARIOS", ""));
    }

    private int run(String[] args, String summary) throws Exception {
        return run(args, GapConfig.from(Map.of()), FailureConfig.from(Map.of()), summary);
    }

    private int run(String[] args, GapConfig gaps, FailureConfig failures, String summary) throws Exception {
        return AgentMain.run(args, config(), gaps, failures, summary, out);
    }

    @Test
    void showsUsageForUnknownCommand() throws Exception {
        assertThat(run(new String[] {"yap"}, null)).isEqualTo(64);
        assertThat(run(new String[0], null)).isEqualTo(64);
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Kullanım: senaryo", "eksik-test", "hata-analizi");
    }

    @Test
    void writesReportFileAndAppendsToCiSummary() throws Exception {
        Path summary = Files.writeString(dir.resolve("ozet.md"), "### Önceki adım\n");

        int code = run(new String[] {"senaryo"}, summary.toString());

        assertThat(code).isZero();
        assertThat(Files.readString(dir.resolve("cikti").resolve(AgentMain.REPORT_FILE))).contains("⏭️ Atlandı");
        assertThat(Files.readString(summary)).startsWith("### Önceki adım\n").contains("## 🤖 AI Agent Test");
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("apiKey=yok", "Atlandı", "Rapor:");
    }

    @Test
    void replaysScenarioFileGivenOnCommandLine() throws Exception {
        Path saved = Files.writeString(dir.resolve("s.json"), "{\"scenarios\":[]}");

        int code = run(new String[] {"senaryo", "--senaryolar", saved.toString()}, "");

        assertThat(code).isZero();
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Çalıştırılabilir senaryo yok");
    }

    @Test
    void gapAnalysisWritesItsOwnReportAndAppendsToCiSummary() throws Exception {
        Path summary = Files.writeString(dir.resolve("ozet.md"), "## 🤖 AI Agent Test\n");
        Path reports = GapFixtures.reports(dir);
        GapConfig gaps = GapConfig.from(Map.of(
                "AGENT_COVERAGE", GapFixtures.coverage(dir).toString(),
                "AGENT_TEST_REPORTS", reports.resolve("unit").toString(),
                "AGENT_SOURCES", GapFixtures.sources(dir).toString()));

        int code = run(new String[] {"eksik-test"}, gaps, FailureConfig.from(Map.of()), summary.toString());

        assertThat(code).isZero();
        String report = Files.readString(dir.resolve("cikti").resolve(AgentMain.GAP_REPORT_FILE), StandardCharsets.UTF_8);
        assertThat(report).startsWith("## 🔍 Eksik test analizi").contains("`CalendarService.planned`");
        assertThat(Files.readString(summary, StandardCharsets.UTF_8)).startsWith("## 🤖 AI Agent Test")
                .contains("## 🔍 Eksik test analizi");
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("4 testsiz metot listelendi", "eksik-testler.md");
    }

    @Test
    void gapAnalysisWithoutCoverageReportIsAnEnvironmentError() throws Exception {
        GapConfig gaps = GapConfig.from(Map.of("AGENT_COVERAGE", dir.resolve("yok.xml").toString()));

        int code = run(new String[] {"eksik-test"}, gaps, FailureConfig.from(Map.of()), null);

        assertThat(code).isEqualTo(2);
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Kapsam raporu bulunamadı", "mvn verify");
        assertThat(dir.resolve("cikti").resolve(AgentMain.GAP_REPORT_FILE)).doesNotExist();
    }

    @Test
    void failureAnalysisWritesItsOwnReportAndNeverFailsTheStage() throws Exception {
        Path summary = Files.writeString(dir.resolve("ozet.md"), "");
        Path reports = Files.createDirectories(dir.resolve("unit-test-reports"));
        Files.writeString(reports.resolve("TEST-com.yesilim.service.CalendarServiceTest.xml"), """
                <testsuite name="com.yesilim.service.CalendarServiceTest" tests="1" failures="1">
                  <testcase classname="com.yesilim.service.CalendarServiceTest" name="plannedSkipsPastDays">
                    <failure message="expected: 3 but was: 2">org.opentest4j.AssertionFailedError</failure>
                  </testcase>
                </testsuite>
                """);
        FailureConfig failures = FailureConfig.from(Map.of("AGENT_EVIDENCE", reports.toString(),
                "AGENT_FAILED_STAGES", "Unit Test"));

        int code = run(new String[] {"hata-analizi"}, GapConfig.from(Map.of()), failures, summary.toString());

        assertThat(code).isZero();
        String report = Files.readString(dir.resolve("cikti").resolve(AgentMain.FAILURE_REPORT_FILE), StandardCharsets.UTF_8);
        assertThat(report).startsWith("## 🩺 Hata analizi").contains("Kırılan aşamalar: Unit Test",
                "`CalendarServiceTest.plannedSkipsPastDays`");
        assertThat(Files.readString(summary, StandardCharsets.UTF_8)).contains("## 🩺 Hata analizi");
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("1 kırılan test (LLM yorumu yok)", "hata-analizi.md");
    }
}
