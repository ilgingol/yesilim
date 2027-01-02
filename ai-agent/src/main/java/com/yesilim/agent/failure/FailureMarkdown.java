package com.yesilim.agent.failure;

/** Hata analizinin Markdown raporu (CI özet sayfası, artifact ve PR yorumu için). */
public final class FailureMarkdown {

    private static final int MAX_CELL = 160;

    private FailureMarkdown() {
    }

    public static String render(FailureReport report) {
        FailureEvidence evidence = report.evidence();
        StringBuilder md = new StringBuilder("## 🩺 Hata analizi\n\n");
        md.append("**Sonuç:** ").append(report.headline()).append(" · _öneridir; düzeltmeyi insan yapar_\n\n");
        if (!report.failedStages().isEmpty()) {
            md.append("Kırılan aşamalar: ").append(String.join(", ", report.failedStages())).append("\n\n");
        }
        md.append("Kaynak: ").append(evidence.reportFiles()).append(" JUnit raporu · ").append(evidence.logs().size())
                .append(" günlük · ").append(report.source());
        if (!evidence.changes().isEmpty()) {
            md.append(" · ").append(evidence.changes().totalFiles()).append(" değişen dosya");
        }
        if (evidence.masked() > 0) {
            md.append(" · ").append(evidence.masked()).append(" gizli değer maskelendi");
        }
        md.append("\n\n");

        if (!report.causes().isEmpty()) {
            md.append("### Olası nedenler\n\n| Güven | Neden | Tür | Kanıt | Önerilen düzeltme |\n|---|---|---|---|---|\n");
            for (FailureCause cause : report.causes()) {
                String reason = "**" + cell(cause.title()) + "**" + (cause.explanation().isEmpty() ? ""
                        : "<br>" + cell(cause.explanation()));
                String fix = cell(cause.fix()) + (cause.where().isEmpty() ? "" : "<br>`" + cell(cause.where()) + "`");
                md.append("| ").append(confidence(cause.confidence())).append(" | ").append(reason).append(" | ")
                        .append(FailureHints.label(cause.category())).append(" | ").append(String.join(", ", cause.refs()))
                        .append(" | ").append(fix).append(" |\n");
            }
            md.append('\n');
        }
        if (!report.summary().isEmpty()) {
            md.append("> ").append(report.summary().replace("\n", " ")).append("\n\n");
        }
        if (!report.note().isEmpty()) {
            md.append("> ").append(report.note()).append("\n\n");
        }
        if (!report.unexplained().isEmpty() && !report.causes().isEmpty()) {
            md.append("_Hiçbir nedenin açıklamadığı kırılan test: ").append(String.join(", ", report.unexplained()))
                    .append("._\n\n");
        }
        if (report.rejected() > 0) {
            md.append("_LLM'in ").append(report.rejected())
                    .append(" önerisi, verilen kanıtlardan birine dayanmadığı ya da sınırı aştığı için atıldı._\n\n");
        }
        if (!evidence.tests().isEmpty()) {
            md.append("### Kırılan testler\n\n| | Aşama | Test | Tür | İlk bakış (kural) | Mesaj |\n|---|---|---|---|---|---|\n");
            for (FailedTest test : evidence.tests()) {
                md.append("| ").append(test.ref()).append(" | ").append(test.stage()).append(" | `")
                        .append(cell(test.className() + "." + test.name())).append("` | ")
                        .append(test.error() ? "İstisna" : "Doğrulama").append(" | ")
                        .append(FailureHints.label(FailureHints.classify(test))).append(" | ")
                        .append(cell(FailureEvidence.clip(test.message(), MAX_CELL))).append(" |\n");
            }
            if (evidence.totalFailed() > evidence.tests().size()) {
                md.append("\n_").append(evidence.totalFailed() - evidence.tests().size())
                        .append(" kırılan test daha var; tamamı test raporu artifact'larında._\n");
            }
            md.append('\n');
        }
        if (!evidence.changes().isEmpty()) {
            md.append("<details><summary>Bu çalıştırmadaki kod değişikliği</summary>\n\n");
            for (CodeChange change : evidence.changes().files()) {
                md.append("**").append(change.ref()).append(" · `").append(cell(change.file())).append("`** (")
                        .append(change.kind()).append(", +").append(change.added()).append(" −")
                        .append(change.removed()).append(")\n\n```diff\n").append(change.text().replace("```", "'''"))
                        .append("```\n\n");
            }
            if (evidence.changes().totalFiles() > evidence.changes().files().size()) {
                md.append("_").append(evidence.changes().totalFiles() - evidence.changes().files().size())
                        .append(" dosya daha değişti (belge, görsel ya da sınırı aşan dosyalar)._\n\n");
            }
            md.append("</details>\n\n");
        }
        if (!evidence.logs().isEmpty()) {
            md.append("<details><summary>Günlüklerden hata satırları</summary>\n\n");
            for (LogExcerpt log : evidence.logs()) {
                md.append("**").append(log.ref()).append(" · ").append(log.file()).append("** (").append(log.stage())
                        .append(", ").append(log.matches()).append(" hata satırı)\n\n```text\n")
                        .append(log.text().replace("```", "'''")).append("```\n\n");
            }
            md.append("</details>\n");
        }
        return md.toString();
    }


    private static String confidence(String confidence) {
        return switch (confidence) {
            case "YUKSEK" -> "🔴 Yüksek";
            case "ORTA" -> "🟠 Orta";
            default -> "⚪ Düşük";
        };
    }

    private static String cell(String text) {
        return text.replace("|", "\\|").replaceAll("\\s+", " ").strip();
    }
}
