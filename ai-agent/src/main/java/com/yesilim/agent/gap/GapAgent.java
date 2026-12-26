package com.yesilim.agent.gap;

import com.yesilim.agent.config.AgentConfig;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;
import com.yesilim.agent.prompt.ProjectDocs;

import java.io.IOException;
import java.util.List;

/**
 * Eksik test analizi: kapsam raporunu okur, en önemli testsiz metotları seçer, mevcut testlerin adlarıyla birlikte
 * LLM'e verir ve denetlenmiş önerileri raporlar. LLM'e ulaşılamazsa kapsam raporundaki eksikler yine listelenir.
 */
public class GapAgent {

    private final AgentConfig config;
    private final GapConfig gapConfig;
    private final LlmClient llm;

    public GapAgent(AgentConfig config, GapConfig gapConfig, LlmClient llm) {
        this.config = config;
        this.gapConfig = gapConfig;
        this.llm = llm;
    }

    /**
     * @throws IOException kapsam raporu yoksa ya da okunamıyorsa (pipeline yanlış kurulmuş demektir)
     */
    public GapReport run() throws IOException {
        CoverageReport coverage = CoverageReport.parse(gapConfig.coverageXml());
        List<CoverageGap> gaps = coverage.top(gapConfig.maxGaps());
        TestCatalog tests = TestCatalog.read(gapConfig.testReports());
        if (gaps.isEmpty()) {
            return new GapReport(coverage, gaps, tests.size(), List.of(), "", 0, "kapsam raporu", "");
        }
        if (!config.llmAvailable()) {
            return new GapReport(coverage, gaps, tests.size(), List.of(), "", 0, "LLM yok",
                    "LLM_API_KEY tanımlı değil; yalnızca kapsam raporundaki eksikler listelendi.");
        }
        String source = config.llmBaseUrl().replaceFirst("^https?://", "").replaceFirst("[/:].*$", "")
                + " · " + config.llmModel();
        try {
            GapAnalyst.Result result = new GapAnalyst(llm).analyze(gaps, tests, gapConfig.sourceRoot(),
                    ProjectDocs.forGapAnalysis(config.docsPath()));
            return new GapReport(coverage, gaps, tests.size(), result.findings(), result.summary(), result.rejected(),
                    source, "");
        } catch (LlmException e) {
            return new GapReport(coverage, gaps, tests.size(), List.of(), "", 0, "LLM yok",
                    "LLM'den öneri alınamadı (" + e.getMessage() + "); yalnızca kapsam raporundaki eksikler listelendi.");
        }
    }
}
