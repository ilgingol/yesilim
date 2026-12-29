package com.yesilim.agent;

import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.report.AgentReport;
import com.yesilim.agent.report.MarkdownReport;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;

/**
 * Komut satırı girişi.
 * <pre>
 *   senaryo                         LLM'e senaryo ürettirir, çalıştırır, raporlar
 *   senaryo --senaryolar dosya.json Daha önce üretilmiş senaryoları LLM'siz yeniden çalıştırır
 * </pre>
 * Rapor {@code AGENT_OUTPUT_DIR/rapor.md} dosyasına yazılır; {@code GITHUB_STEP_SUMMARY} tanımlıysa (CI) çalıştırmanın
 * özet sayfasına da eklenir. Çıkış kodu: 0 geçti ya da atlandı, 1 kritik bulgu, 2 test ortamı hatası,
 * 3 LLM zorunluyken senaryo alınamadı.
 */
public final class AgentMain {

    public static final String REPORT_FILE = "rapor.md";

    private AgentMain() {
    }

    public static void main(String[] args) throws IOException {
        System.exit(run(args, AgentConfig.fromEnvironment(), System.getenv("GITHUB_STEP_SUMMARY"), System.out));
    }

    static int run(String[] args, AgentConfig config, String stepSummary, PrintStream out) throws IOException {
        if (args.length == 0 || !"senaryo".equals(args[0])) {
            out.println("Kullanım: senaryo [--senaryolar dosya.json]");
            return 64;
        }
        Path replay = args.length >= 3 && "--senaryolar".equals(args[1]) ? Path.of(args[2]) : null;
        out.println("AI ajanı başlıyor: " + config);

        AgentReport report = new ScenarioAgent(config, new LlmClient(config), Clock.systemDefaultZone()).run(replay);
        String markdown = MarkdownReport.render(report);

        Files.createDirectories(config.outputDir());
        Path file = config.outputDir().resolve(REPORT_FILE);
        Files.writeString(file, markdown, StandardCharsets.UTF_8);
        if (stepSummary != null && !stepSummary.isBlank()) {
            Files.writeString(Path.of(stepSummary), markdown + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        out.println(report.verdict().label() + (report.reason().isBlank() ? "" : " — " + report.reason()));
        out.println("Rapor: " + file.toAbsolutePath());
        return report.verdict().exitCode();
    }
}
