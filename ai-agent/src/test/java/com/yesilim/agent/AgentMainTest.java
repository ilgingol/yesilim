package com.yesilim.agent;

import com.yesilim.agent.config.AgentConfig;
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

    @Test
    void showsUsageForUnknownCommand() throws Exception {
        assertThat(AgentMain.run(new String[] {"yap"}, config(), GapConfig.from(Map.of()), null, out)).isEqualTo(64);
        assertThat(AgentMain.run(new String[0], config(), GapConfig.from(Map.of()), null, out)).isEqualTo(64);
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Kullanım: senaryo", "eksik-test");
    }

    @Test
    void writesReportFileAndAppendsToCiSummary() throws Exception {
        Path summary = Files.writeString(dir.resolve("ozet.md"), "### Önceki adım\n");

        int code = AgentMain.run(new String[] {"senaryo"}, config(), GapConfig.from(Map.of()), summary.toString(), out);

        assertThat(code).isZero();
        assertThat(Files.readString(dir.resolve("cikti").resolve(AgentMain.REPORT_FILE))).contains("⏭️ Atlandı");
        assertThat(Files.readString(summary)).startsWith("### Önceki adım\n").contains("## 🤖 AI Agent Test");
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("apiKey=yok", "Atlandı", "Rapor:");
    }

    @Test
    void replaysScenarioFileGivenOnCommandLine() throws Exception {
        Path saved = Files.writeString(dir.resolve("s.json"), "{\"scenarios\":[]}");

        int code = AgentMain.run(new String[] {"senaryo", "--senaryolar", saved.toString()}, config(),
                GapConfig.from(Map.of()), "", out);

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

        int code = AgentMain.run(new String[] {"eksik-test"}, config(), gaps, summary.toString(), out);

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

        int code = AgentMain.run(new String[] {"eksik-test"}, config(), gaps, null, out);

        assertThat(code).isEqualTo(2);
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Kapsam raporu bulunamadı", "mvn verify");
        assertThat(dir.resolve("cikti").resolve(AgentMain.GAP_REPORT_FILE)).doesNotExist();
    }
}
