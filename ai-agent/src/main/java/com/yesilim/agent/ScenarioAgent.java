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
import com.yesilim.agent.scenario.Scenario;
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
 * LLM'in ürettiklerine ek olarak repoda duran <b>sabit senaryolar</b> ({@code senaryolar/sabit-senaryolar.json}) her
 * çalıştırmada yürütülür. Böylece LLM'e ulaşılamasa da aşama gerçekten test yapar ve önceden bulunmuş hatalar
 * (ör. boş 401/403 yanıtları) tekrar sınanır. {@code AGENT_REQUIRE_LLM} açıksa (CI'da {@code main}, yani deploy
 * öncesi) LLM'den senaryo alınamaması aşamayı {@link Verdict#INCOMPLETE} yapar ve pipeline durur.
 * <p>
 * LLM'in ürettiği senaryolar {@code senaryolar.json} dosyasına yazılır; aynı senaryolar LLM'siz yeniden
 * çalıştırılabilir ({@code --senaryolar}). Böylece CI'da bulunan bir hata yerelde birebir tekrarlanır.
 */
public class ScenarioAgent {

    public static final String SCENARIO_FILE = "senaryolar.json";
    /** Sabit senaryo dosyasının en fazla senaryo sayısı (LLM sınırından bağımsız). */
    static final int MAX_FIXED_SCENARIOS = 50;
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
     * @param replay daha önce üretilmiş senaryo dosyası; {@code null} ise sabit senaryolar ve LLM'in ürettikleri çalışır
     */
    public AgentReport run(Path replay) {
        LocalDateTime startedAt = LocalDateTime.now(clock);
        String documentation = ProjectDocs.forScenarios(config.docsPath());
        List<String> notes = new ArrayList<>();
        List<Scenario> scenarios = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        String source;
        String llmProblem = null;

        if (replay != null) {
            source = "dosya: " + replay.getFileName();
            add(ScenarioParser.parse(readJson(replay), MAX_FIXED_SCENARIOS), scenarios, rejected);
        } else {
            int fixed = 0;
            if (config.fixedScenarios() != null && Files.isRegularFile(config.fixedScenarios())) {
                fixed = add(ScenarioParser.parse(readJson(config.fixedScenarios()), MAX_FIXED_SCENARIOS), scenarios, rejected);
            }
            String llmSource = host(config.llmBaseUrl()) + " · " + config.llmModel();
            if (!config.llmAvailable()) {
                llmProblem = "LLM_API_KEY tanımlı değil";
            } else {
                try {
                    JsonNode generated = new ScenarioGenerator(llm).generate(documentation, config.maxScenarios(),
                            LocalDate.now(clock));
                    writeJson(generated);
                    int usable = add(ScenarioParser.parse(generated, config.maxScenarios()), scenarios, rejected);
                    if (usable == 0) {
                        llmProblem = "LLM'in yanıtında çalıştırılabilir senaryo yok";
                    } else if (usable < ScenarioGenerator.MIN_SCENARIOS) {
                        notes.add("LLM yalnızca " + usable + " çalıştırılabilir senaryo üretti (en az "
                                + ScenarioGenerator.MIN_SCENARIOS + " istendi, istek bir kez yinelendi).");
                    }
                } catch (LlmException e) {
                    llmProblem = e.getMessage();
                }
            }
            source = (llmProblem == null ? llmSource : "LLM yok") + (fixed > 0 ? " + " + fixed + " sabit senaryo" : "");
            if (llmProblem != null && fixed == 0 && rejected.isEmpty()) {
                return AgentReport.withoutResults(config.requireLlm() ? Verdict.INCOMPLETE : Verdict.SKIPPED, source,
                        startedAt, llmProblem + "; senaryo üretilemedi, uygulama sınanmadı");
            }
            if (llmProblem != null) {
                notes.add("LLM'den senaryo alınamadı (" + llmProblem + "); yalnızca sabit senaryolar çalıştırıldı.");
            }
        }

        if (scenarios.isEmpty()) {
            Verdict verdict = llmProblem != null && config.requireLlm() ? Verdict.INCOMPLETE : Verdict.SKIPPED;
            return new AgentReport(verdict, source, startedAt, "Çalıştırılabilir senaryo yok", List.of(),
                    rejected, Analysis.NONE, notes);
        }

        List<ScenarioResult> results;
        try {
            AppClient app = new AppClient(config.appBaseUrl());
            results = new ScenarioRunner(app, new TestAccounts(app, config.adminEmail())).runAll(scenarios);
        } catch (AppUnavailableException e) {
            return AgentReport.withoutResults(Verdict.ERROR, source, startedAt, e.getMessage());
        }

        Analysis analysis = Analysis.NONE;
        if (config.llmAvailable() && llmProblem == null) {
            try {
                analysis = new ResultAnalyst(llm).analyze(results, documentation);
            } catch (LlmException e) {
                notes.add("Beklenmeyen sonuçlar LLM'e yorumlatılamadı: " + e.getMessage());
            }
        }
        return new AgentReport(verdict(results, llmProblem), source, startedAt, reason(results, llmProblem), results,
                rejected, analysis, notes);
    }

    private Verdict verdict(List<ScenarioResult> results, String llmProblem) {
        if (results.stream().anyMatch(ScenarioResult::hasCritical)) {
            return Verdict.FAILED;
        }
        return llmProblem != null && config.requireLlm() ? Verdict.INCOMPLETE : Verdict.PASSED;
    }

    private String reason(List<ScenarioResult> results, String llmProblem) {
        boolean critical = results.stream().anyMatch(ScenarioResult::hasCritical);
        return !critical && llmProblem != null && config.requireLlm()
                ? "Bu dalda LLM zorunlu (AGENT_REQUIRE_LLM): " + llmProblem : "";
    }

    private static int add(ScenarioSet set, List<Scenario> scenarios, List<String> rejected) {
        scenarios.addAll(set.accepted());
        rejected.addAll(set.rejected());
        return set.accepted().size();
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
