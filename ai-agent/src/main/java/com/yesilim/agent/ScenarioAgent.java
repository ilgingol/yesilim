package com.yesilim.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yesilim.agent.analysis.Analysis;
import com.yesilim.agent.analysis.ResultAnalyst;
import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;
import com.yesilim.agent.prompt.ProjectDocs;
import com.yesilim.agent.report.AgentReport;
import com.yesilim.agent.report.Verdict;
import com.yesilim.agent.run.AppClient;
import com.yesilim.agent.run.AppUnavailableException;
import com.yesilim.agent.run.ScenarioResult;
import com.yesilim.agent.run.ScenarioRunner;
import com.yesilim.agent.run.TestAccounts;
import com.yesilim.agent.scenario.ScenarioGenerator;
import com.yesilim.agent.scenario.ScenarioParser;
import com.yesilim.agent.scenario.ScenarioSet;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Senaryo görevi baştan sona: belgeyi oku → LLM'e senaryo ürettir → denetle → uygulamada çalıştır → kurallarla yargıla →
 * beklenmeyen sonuçları LLM'e yorumlat → rapor.
 * <p>
 * Üretilen senaryolar {@code senaryolar.json} dosyasına yazılır; aynı senaryolar LLM'siz yeniden çalıştırılabilir
 * ({@code --senaryolar}). Böylece CI'da bulunan bir hata yerelde birebir tekrarlanır.
 */
public class ScenarioAgent {

    public static final String SCENARIO_FILE = "senaryolar.json";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AgentConfig config;
    private final LlmClient llm;
    private final Clock clock;

    public ScenarioAgent(AgentConfig config, LlmClient llm, Clock clock) {
        this.config = config;
        this.llm = llm;
        this.clock = clock;
    }

    /**
     * @param replay daha önce üretilmiş senaryo dosyası; {@code null} ise senaryolar LLM'e ürettirilir
     */
    public AgentReport run(Path replay) {
        LocalDateTime startedAt = LocalDateTime.now(clock);
        String source = replay == null ? host(config.llmBaseUrl()) + " · " + config.llmModel() : "dosya: " + replay.getFileName();
        String documentation = ProjectDocs.forScenarios(config.docsPath());

        JsonNode generated;
        if (replay != null) {
            generated = readJson(replay);
        } else if (!config.llmAvailable()) {
            return AgentReport.withoutResults(Verdict.SKIPPED, source, startedAt,
                    "LLM_API_KEY tanımlı değil; senaryo üretilemedi, uygulama sınanmadı");
        } else {
            try {
                generated = new ScenarioGenerator(llm).generate(documentation, config.maxScenarios(), LocalDate.now(clock));
            } catch (LlmException e) {
                return AgentReport.withoutResults(Verdict.SKIPPED, source, startedAt, e.getMessage());
            }
            writeJson(generated);
        }

        ScenarioSet scenarios = ScenarioParser.parse(generated, config.maxScenarios());
        if (scenarios.accepted().isEmpty()) {
            return new AgentReport(Verdict.SKIPPED, source, startedAt, "Çalıştırılabilir senaryo yok", List.of(),
                    scenarios.rejected(), Analysis.NONE, List.of());
        }

        List<ScenarioResult> results;
        try {
            AppClient app = new AppClient(config.appBaseUrl());
            results = new ScenarioRunner(app, new TestAccounts(app, config.adminEmail())).runAll(scenarios.accepted());
        } catch (AppUnavailableException e) {
            return AgentReport.withoutResults(Verdict.ERROR, source, startedAt, e.getMessage());
        }

        List<String> notes = new ArrayList<>();
        Analysis analysis = Analysis.NONE;
        if (config.llmAvailable()) {
            try {
                analysis = new ResultAnalyst(llm).analyze(results, documentation);
            } catch (LlmException e) {
                notes.add("Beklenmeyen sonuçlar LLM'e yorumlatılamadı: " + e.getMessage());
            }
        }
        Verdict verdict = results.stream().anyMatch(ScenarioResult::hasCritical) ? Verdict.FAILED : Verdict.PASSED;
        return new AgentReport(verdict, source, startedAt, "", results, scenarios.rejected(), analysis, notes);
    }

    private void writeJson(JsonNode generated) {
        try {
            Files.createDirectories(config.outputDir());
            JSON.writerWithDefaultPrettyPrinter().writeValue(config.outputDir().resolve(SCENARIO_FILE).toFile(), generated);
        } catch (IOException e) {
            throw new UncheckedIOException("Senaryolar kaydedilemedi", e);
        }
    }

    private static JsonNode readJson(Path file) {
        try {
            return JSON.readTree(file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException("Senaryo dosyası okunamadı: " + file, e);
        }
    }

    private static String host(String url) {
        return url.replaceFirst("^https?://", "").replaceFirst("[/:].*$", "");
    }
}
