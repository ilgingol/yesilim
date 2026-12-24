package com.yesilim.agent.report;

import com.yesilim.agent.analysis.Analysis;
import com.yesilim.agent.analysis.Review;
import com.yesilim.agent.oracle.Finding;
import com.yesilim.agent.oracle.Severity;
import com.yesilim.agent.run.ScenarioResult;
import com.yesilim.agent.run.StepResult;
import com.yesilim.agent.scenario.Actor;
import com.yesilim.agent.scenario.Scenario;
import com.yesilim.agent.scenario.Step;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownReportTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 24, 12, 0);

    private static ScenarioResult result(String id, String title, int status, int expected, List<Finding> findings) {
        Step step = new Step(Actor.USER, "GET", "/api/plants/20", null, expected);
        Scenario scenario = new Scenario(id, title, "GUVENLIK", "Veri yalıtımını sınar", List.of(step));
        return new ScenarioResult(scenario, List.of(new StepResult(id + "#1", step, "/api/plants/20", status, 35,
                "{\"id\":20}", findings)));
    }

    @Test
    void failedReportLeadsWithVerdictAndCriticalFindings() {
        ScenarioResult critical = result("S01", "Başkasının | bitkisi", 200, 404, List.of(
                new Finding(Severity.CRITICAL, "FOREIGN_DATA", "USER başka bir kullanıcının bitkisine erişti"),
                new Finding(Severity.WARNING, "UNEXPECTED_STATUS", "Beklenen HTTP 404, gelen 200")));
        ScenarioResult clean = result("S02", "Temiz", 404, 404, List.of());
        Analysis analysis = new Analysis(List.of(new Review("S01#1", "OLASI_HATA", "404 olmalıydı")), "Yalıtım bozuk");

        String md = MarkdownReport.render(new AgentReport(Verdict.FAILED, "groq · model", START, "", List.of(critical, clean),
                List.of("S03: adım yok"), analysis, List.of("Bir not")));

        assertThat(md).startsWith("## 🤖 AI Agent Test\n\n**Sonuç:** ❌ Kritik bulgu var, pipeline durduruldu")
                .contains("Senaryo kaynağı: groq · model · Başlangıç: 24.12.2026 12:00")
                .contains("| 2 | 2 | 1 | 1 |")
                .contains("| ❌ | S01 · Başkasının \\| bitkisi | GUVENLIK |", "| ✅ | S02 · Temiz | GUVENLIK |")
                .contains("### ❌ Kritik bulgular", "**FOREIGN_DATA** · S01#1", "`GET /api/plants/20` → HTTP 200")
                .contains("### ⚠️ İncelenmesi gerekenler", "OLASI_HATA: 404 olmalıydı")
                .contains("### LLM değerlendirmesi\n\nYalıtım bozuk")
                .contains("### Çalıştırılmayan senaryolar", "- S03: adım yok")
                .contains("> Bir not")
                .contains("<details>", "_Veri yalıtımını sınar_", "| S01#1 | USER | `GET /api/plants/20` | 404 | 200 | 35 ms |");
        assertThat(md.indexOf("Kritik bulgular")).isLessThan(md.indexOf("İncelenmesi gerekenler"));
    }

    @Test
    void passedReportHasNoCriticalOrWarningSections() {
        String md = MarkdownReport.render(new AgentReport(Verdict.PASSED, "groq · model", START, "",
                List.of(result("S01", "Temiz", 404, 404, List.of())), List.of(), Analysis.NONE, List.of()));

        assertThat(md).contains("✅ Kritik bulgu yok").doesNotContain("Kritik bulgular", "İncelenmesi gerekenler",
                "LLM değerlendirmesi", "Çalıştırılmayan");
    }

    @Test
    void skippedReportExplainsWhy() {
        String md = MarkdownReport.render(AgentReport.withoutResults(Verdict.SKIPPED, "groq · model", START,
                "LLM_API_KEY tanımlı değil"));

        assertThat(md).contains("**Sonuç:** ⏭️ Atlandı — LLM_API_KEY tanımlı değil").doesNotContain("<details>");
    }
}
