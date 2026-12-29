package com.yesilim.agent;

import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.failure.FailureAgent;
import com.yesilim.agent.failure.FailureConfig;
import com.yesilim.agent.failure.FailureMarkdown;
import com.yesilim.agent.failure.FailureReport;
import com.yesilim.agent.failure.SecretMasker;
import com.yesilim.agent.gap.GapAgent;
import com.yesilim.agent.gap.GapConfig;
import com.yesilim.agent.gap.GapMarkdown;
import com.yesilim.agent.gap.GapReport;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.report.AgentReport;
import com.yesilim.agent.report.MarkdownReport;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;

/**
 * Komut satırı girişi.
 * <pre>
 *   senaryo                         LLM'e senaryo ürettirir, çalıştırır, raporlar
 *   senaryo --senaryolar dosya.json Daha önce üretilmiş senaryoları LLM'siz yeniden çalıştırır
 *   eksik-test                      Kapsam raporunu ve mevcut testleri inceleyip eksik test durumlarını önerir
 *   hata-analizi                    Kırılan testleri ve günlükleri inceleyip olası nedenleri ve düzeltmeleri önerir
 * </pre>
 * Raporlar {@code AGENT_OUTPUT_DIR} altına yazılır ({@code rapor.md}, {@code eksik-testler.md},
 * {@code hata-analizi.md});
 * {@code GITHUB_STEP_SUMMARY} tanımlıysa (CI) çalıştırmanın özet sayfasına da eklenir.
 * Çıkış kodu (senaryo): 0 geçti ya da atlandı, 1 kritik bulgu, 2 test ortamı hatası, 3 LLM zorunluyken senaryo
 * alınamadı. Eksik test analizi tavsiye niteliğindedir: 0, yalnızca kapsam raporu yoksa 2. Hata analizi pipeline
 * zaten kırıldıktan sonra çalışır ve her zaman 0 döner.
 */
public final class AgentMain {

    public static final String REPORT_FILE = "rapor.md";
    public static final String GAP_REPORT_FILE = "eksik-testler.md";
    public static final String FAILURE_REPORT_FILE = "hata-analizi.md";
    private static final String USAGE = "Kullanım: senaryo [--senaryolar dosya.json] | eksik-test | hata-analizi";

    private AgentMain() {
    }

    public static void main(String[] args) throws IOException {
        System.exit(run(args, AgentConfig.fromEnvironment(), GapConfig.fromEnvironment(), FailureConfig.fromEnvironment(),
                System.getenv("GITHUB_STEP_SUMMARY"), System.out));
    }

    static int run(String[] args, AgentConfig config, GapConfig gapConfig, FailureConfig failureConfig,
                   String stepSummary, PrintStream out) throws IOException {
        if (args.length > 0 && "eksik-test".equals(args[0])) {
            return gaps(config, gapConfig, stepSummary, out);
        }
        if (args.length > 0 && "hata-analizi".equals(args[0])) {
            return failures(config, failureConfig, stepSummary, out);
        }
        if (args.length == 0 || !"senaryo".equals(args[0])) {
            out.println(USAGE);
            return 64;
        }
        Path replay = args.length >= 3 && "--senaryolar".equals(args[1]) ? Path.of(args[2]) : null;
        out.println("AI ajanı başlıyor: " + config);

        AgentReport report = new ScenarioAgent(config, new LlmClient(config), Clock.systemDefaultZone()).run(replay);
        Path file = write(config, REPORT_FILE, MarkdownReport.render(report), stepSummary);
        out.println(report.verdict().label() + (report.reason().isBlank() ? "" : " — " + report.reason()));
        out.println("Rapor: " + file.toAbsolutePath());
        return report.verdict().exitCode();
    }

    private static int gaps(AgentConfig config, GapConfig gapConfig, String stepSummary, PrintStream out)
            throws IOException {
        out.println("Eksik test analizi başlıyor: kapsam=" + gapConfig.coverageXml() + ", " + config);
        GapReport report;
        try {
            report = new GapAgent(config, gapConfig, new LlmClient(config)).run();
        } catch (NoSuchFileException e) {
            out.println("Kapsam raporu bulunamadı: " + gapConfig.coverageXml().toAbsolutePath()
                    + " (önce backend'de 'mvn verify' çalıştırılmalı)");
            return 2;
        }
        Path file = write(config, GAP_REPORT_FILE, GapMarkdown.render(report), stepSummary);
        out.println(report.headline());
        out.println("Rapor: " + file.toAbsolutePath());
        return 0;
    }

    private static int failures(AgentConfig config, FailureConfig failureConfig, String stepSummary, PrintStream out)
            throws IOException {
        out.println("Hata analizi başlıyor: kanıt=" + failureConfig.evidence() + ", " + config);
        FailureReport report = new FailureAgent(config, failureConfig, new LlmClient(config),
                SecretMasker.fromEnvironment(System.getenv())).run();
        Path file = write(config, FAILURE_REPORT_FILE, FailureMarkdown.render(report), stepSummary);
        out.println(report.headline());
        out.println("Rapor: " + file.toAbsolutePath());
        return 0;
    }

    private static Path write(AgentConfig config, String name, String markdown, String stepSummary) throws IOException {
        Files.createDirectories(config.outputDir());
        Path file = config.outputDir().resolve(name);
        Files.writeString(file, markdown, StandardCharsets.UTF_8);
        if (stepSummary != null && !stepSummary.isBlank()) {
            Files.writeString(Path.of(stepSummary), markdown + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        return file;
    }
}
