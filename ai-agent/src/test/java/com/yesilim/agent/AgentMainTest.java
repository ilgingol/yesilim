package com.yesilim.agent;

import com.yesilim.agent.config.AgentConfig;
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
        assertThat(AgentMain.run(new String[] {"yap"}, config(), null, out)).isEqualTo(64);
        assertThat(AgentMain.run(new String[0], config(), null, out)).isEqualTo(64);
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Kullanım: senaryo");
    }

    @Test
    void writesReportFileAndAppendsToCiSummary() throws Exception {
        Path summary = Files.writeString(dir.resolve("ozet.md"), "### Önceki adım\n");

        int code = AgentMain.run(new String[] {"senaryo"}, config(), summary.toString(), out);

        assertThat(code).isZero();
        assertThat(Files.readString(dir.resolve("cikti").resolve(AgentMain.REPORT_FILE))).contains("⏭️ Atlandı");
        assertThat(Files.readString(summary)).startsWith("### Önceki adım\n").contains("## 🤖 AI Agent Test");
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("apiKey=yok", "Atlandı", "Rapor:");
    }

    @Test
    void replaysScenarioFileGivenOnCommandLine() throws Exception {
        Path saved = Files.writeString(dir.resolve("s.json"), "{\"scenarios\":[]}");

        int code = AgentMain.run(new String[] {"senaryo", "--senaryolar", saved.toString()}, config(), "", out);

        assertThat(code).isZero();
        assertThat(console.toString(StandardCharsets.UTF_8)).contains("Çalıştırılabilir senaryo yok");
    }
}
