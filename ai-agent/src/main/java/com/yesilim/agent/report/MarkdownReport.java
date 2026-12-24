package com.yesilim.agent.report;

import com.yesilim.agent.analysis.Review;
import com.yesilim.agent.oracle.Finding;
import com.yesilim.agent.run.ScenarioResult;
import com.yesilim.agent.run.StepResult;

import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Raporu Markdown olarak yazar. CI'da çalıştırmanın özet sayfasında ve artifact olarak görünür; önce karar ve kritik
 * bulgular, sonra incelenecek sapmalar, en sonda bütün senaryoların ayrıntısı gelir.
 */
public final class MarkdownReport {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private MarkdownReport() {
    }

    public static String render(AgentReport report) {
        StringBuilder md = new StringBuilder();
        md.append("## 🤖 AI Agent Test\n\n");
        md.append("**Sonuç:** ").append(report.verdict().label());
        if (!report.reason().isBlank()) {
            md.append(" — ").append(report.reason());
        }
        md.append("\n\n");
        md.append("Senaryo kaynağı: ").append(report.source()).append(" · Başlangıç: ").append(TIME.format(report.startedAt()))
                .append("\n\n");
        if (report.results().isEmpty()) {
            notes(md, report);
            return md.toString();
        }
        summary(md, report);
        critical(md, report);
        warnings(md, report);
        if (!report.analysis().summary().isBlank()) {
            md.append("### LLM değerlendirmesi\n\n").append(report.analysis().summary()).append("\n\n");
        }
        if (!report.rejected().isEmpty()) {
            md.append("### Çalıştırılmayan senaryolar\n\nLLM'in ürettiği ama kurallara uymadığı için çalıştırılmayanlar:\n\n");
            report.rejected().forEach(r -> md.append("- ").append(r).append('\n'));
            md.append('\n');
        }
        notes(md, report);
        details(md, report);
        return md.toString();
    }

    private static void summary(StringBuilder md, AgentReport report) {
        long steps = report.results().stream().mapToLong(r -> r.steps().size()).sum();
        long critical = report.results().stream().flatMap(r -> r.findings().stream()).filter(Finding::isCritical).count();
        long warnings = report.results().stream().flatMap(r -> r.findings().stream()).filter(f -> !f.isCritical()).count();
        md.append("| Senaryo | Adım | Kritik bulgu | Uyarı |\n|---|---|---|---|\n");
        md.append("| ").append(report.results().size()).append(" | ").append(steps).append(" | ").append(critical)
                .append(" | ").append(warnings).append(" |\n\n");
        md.append("| | Senaryo | Kategori |\n|---|---|---|\n");
        for (ScenarioResult result : report.results()) {
            String icon = result.hasCritical() ? "❌" : result.hasWarning() ? "⚠️" : "✅";
            md.append("| ").append(icon).append(" | ").append(result.scenario().id()).append(" · ")
                    .append(cell(result.scenario().title())).append(" | ").append(result.scenario().category()).append(" |\n");
        }
        md.append('\n');
    }

    private static void critical(StringBuilder md, AgentReport report) {
        if (report.results().stream().noneMatch(ScenarioResult::hasCritical)) {
            return;
        }
        md.append("### ❌ Kritik bulgular\n\n");
        for (ScenarioResult result : report.results()) {
            for (StepResult step : result.steps()) {
                for (Finding finding : step.findings()) {
                    if (finding.isCritical()) {
                        md.append("- **").append(finding.rule()).append("** · ").append(step.ref()).append(" ")
                                .append(cell(result.scenario().title())).append(": ").append(finding.message())
                                .append("  \n  `").append(request(step)).append("` → HTTP ").append(step.status());
                        if (!step.bodyExcerpt().isBlank()) {
                            md.append("  \n  Yanıt: `").append(inline(step.bodyExcerpt())).append('`');
                        }
                        md.append('\n');
                    }
                }
            }
        }
        md.append('\n');
    }

    private static void warnings(StringBuilder md, AgentReport report) {
        Map<String, Review> reviews = report.analysis().byRef();
        StringBuilder rows = new StringBuilder();
        for (ScenarioResult result : report.results()) {
            for (StepResult step : result.steps()) {
                for (Finding finding : step.findings()) {
                    if (!finding.isCritical()) {
                        Review review = reviews.get(step.ref());
                        boolean reviewed = review != null && "UNEXPECTED_STATUS".equals(finding.rule());
                        rows.append("| ").append(step.ref()).append(" | `").append(request(step)).append("` | ")
                                .append(cell(finding.message())).append(" | ")
                                .append(reviewed ? review.verdict() + ": " + cell(review.explanation()) : "")
                                .append(" |\n");
                    }
                }
            }
        }
        if (!rows.isEmpty()) {
            md.append("### ⚠️ İncelenmesi gerekenler\n\nPipeline'ı durdurmaz. Beklenen kodu LLM yazdığı için yanılmış olabilir; ")
                    .append("son sütun LLM'in yorumudur.\n\n| Adım | İstek | Sapma | Değerlendirme |\n|---|---|---|---|\n")
                    .append(rows).append('\n');
        }
    }

    private static void notes(StringBuilder md, AgentReport report) {
        if (!report.notes().isEmpty()) {
            report.notes().forEach(n -> md.append("> ").append(n).append('\n'));
            md.append('\n');
        }
    }

    private static void details(StringBuilder md, AgentReport report) {
        md.append("<details><summary>Bütün senaryolar ve adımlar</summary>\n\n");
        for (ScenarioResult result : report.results()) {
            md.append("#### ").append(result.scenario().id()).append(" · ").append(result.scenario().title())
                    .append(" (").append(result.scenario().category()).append(")\n\n");
            if (!result.scenario().rationale().isBlank()) {
                md.append("_").append(result.scenario().rationale()).append("_\n\n");
            }
            md.append("| Adım | Rol | İstek | Beklenen | Gelen | Süre |\n|---|---|---|---|---|---|\n");
            for (StepResult step : result.steps()) {
                md.append("| ").append(step.ref()).append(" | ").append(step.step().actor()).append(" | `")
                        .append(request(step)).append("` | ").append(step.step().expectStatus()).append(" | ")
                        .append(step.status()).append(" | ").append(step.durationMillis()).append(" ms |\n");
            }
            md.append('\n');
        }
        md.append("</details>\n");
    }

    private static String request(StepResult step) {
        return step.step().method() + " " + inline(step.resolvedPath());
    }

    private static String cell(String text) {
        return text.replace("|", "\\|").replace("\n", " ");
    }

    private static String inline(String text) {
        return cell(text).replace("`", "'");
    }
}
