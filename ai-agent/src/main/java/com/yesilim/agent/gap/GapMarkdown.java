package com.yesilim.agent.gap;

import java.util.Locale;

/** Eksik test analizinin Markdown raporu (CI özet sayfası, artifact ve PR yorumu için). */
public final class GapMarkdown {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private GapMarkdown() {
    }

    public static String render(GapReport report) {
        CoverageReport coverage = report.coverage();
        StringBuilder md = new StringBuilder("## 🔍 Eksik test analizi\n\n");
        md.append("**Sonuç:** ").append(report.headline()).append(" · _tavsiye niteliğinde, pipeline'ı durdurmaz_\n\n");
        md.append("Kaynak: JaCoCo kapsam raporu (unit + entegrasyon) · ").append(report.testCount())
                .append(" mevcut test · ").append(report.source()).append("\n\n");
        md.append("| Satır kapsamı (tüm kod) | Dal kapsamı (tüm kod) | Testsiz satırı ya da dalı olan metot |\n|---|---|---|\n");
        md.append(String.format(TR, "| %%%.1f | %%%.1f | %d", coverage.linePercent(), coverage.branchPercent(),
                coverage.gaps().size()));
        if (coverage.gaps().size() > report.gaps().size()) {
            md.append(" (en önemli ").append(report.gaps().size()).append(" tanesi incelendi)");
        }
        md.append(" |\n\n");

        if (!report.findings().isEmpty()) {
            md.append("### Önerilen testler\n\n| Öncelik | Nerede | Eksik durum | Neden önemli | Önerilen test | Teknik |\n")
                    .append("|---|---|---|---|---|---|\n");
            for (GapFinding finding : report.findings()) {
                String where = report.gaps().stream().filter(g -> g.ref().equals(finding.ref())).findFirst()
                        .map(g -> finding.ref() + " `" + g.displayName() + "`").orElse(finding.ref());
                md.append("| ").append(priority(finding.priority())).append(" | ").append(where)
                        .append(" | ").append(cell(finding.missingCase())).append(" | ").append(cell(finding.why()))
                        .append(" | ").append(finding.test().isEmpty() ? "" : "`" + cell(finding.test()) + "`")
                        .append(" | ").append(technique(finding.technique())).append(" |\n");
            }
            md.append('\n');
        }
        if (!report.summary().isEmpty()) {
            md.append("> ").append(report.summary().replace("\n", " ")).append("\n\n");
        }
        if (!report.note().isEmpty()) {
            md.append("> ").append(report.note()).append("\n\n");
        }
        if (report.rejected() > 0) {
            md.append("_LLM'in ").append(report.rejected()).append(" önerisi, verilen eksiklerden birine dayanmadığı, ")
                    .append("başka bir sınıfın testini önerdiği ya da sınırı aştığı için atıldı._\n\n");
        }
        if (!report.gaps().isEmpty()) {
            md.append("<details><summary>Testsiz kalan metotlar (kapsam raporundan)</summary>\n\n")
                    .append("| | Metot | Satırlar | Hiç çalışmayan satır | Hiç denenmemiş dal |\n|---|---|---|---|---|\n");
            for (CoverageGap gap : report.gaps()) {
                md.append("| ").append(gap.ref()).append(" | `").append(gap.displayName()).append("` | ")
                        .append(gap.firstLine()).append('–').append(gap.lastLine()).append(" | ")
                        .append(gap.missedLines()).append(" | ").append(gap.missedBranches()).append(" |\n");
            }
            md.append("\n</details>\n");
        }
        return md.toString();
    }

    private static String priority(String priority) {
        return switch (priority) {
            case "YUKSEK" -> "🔴 Yüksek";
            case "ORTA" -> "🟠 Orta";
            default -> "⚪ Düşük";
        };
    }

    private static String technique(String technique) {
        return switch (technique) {
            case "SINIR_DEGER" -> "Sınır değer";
            case "DENKLIK_SINIFI" -> "Denklik sınıfı";
            case "KARAR_TABLOSU" -> "Karar tablosu";
            case "DURUM_GECISI" -> "Durum geçişi";
            case "HATA_DURUMU" -> "Hata durumu";
            default -> "Diğer";
        };
    }

    private static String cell(String text) {
        return text.replace("\r", "").replace("\n", " ").replace("|", "\\|");
    }
}
