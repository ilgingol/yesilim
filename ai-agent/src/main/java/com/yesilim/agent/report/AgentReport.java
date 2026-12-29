package com.yesilim.agent.report;

import com.yesilim.agent.analysis.Analysis;
import com.yesilim.agent.run.ScenarioResult;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Raporun bütün içeriği.
 *
 * @param source   senaryoların kaynağı (ör. "api.groq.com · openai/gpt-oss-120b" ya da yeniden çalıştırılan dosya)
 * @param reason   atlandıysa ya da hata olduysa nedeni; yoksa boş
 * @param notes    rapora eklenecek ek bilgiler (ör. LLM analizi yapılamadı)
 */
public record AgentReport(Verdict verdict, String source, LocalDateTime startedAt, String reason,
                          List<ScenarioResult> results, List<String> rejected, Analysis analysis, List<String> notes) {

    public AgentReport {
        results = List.copyOf(results);
        rejected = List.copyOf(rejected);
        notes = List.copyOf(notes);
    }

    public static AgentReport withoutResults(Verdict verdict, String source, LocalDateTime startedAt, String reason) {
        return new AgentReport(verdict, source, startedAt, reason, List.of(), List.of(), Analysis.NONE, List.of());
    }
}
