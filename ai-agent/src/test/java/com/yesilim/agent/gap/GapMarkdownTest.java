package com.yesilim.agent.gap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GapMarkdownTest {

    private static final CoverageGap PLANNED = new CoverageGap("G01", "com.yesilim.service", "CalendarService",
            "CalendarService.java", "planned", 87, 114, 0, 8, List.of(), List.of(93));
    private static final CoverageGap PUT = new CoverageGap("G02", "com.yesilim.service", "ResilientWeatherService$TtlCache",
            "ResilientWeatherService.java", "put", 121, 130, 3, 5, List.of(122), List.of(121));
    private static final CoverageReport COVERAGE = new CoverageReport(13, 987, 30, 270, List.of(PLANNED, PUT, PUT));

    private static GapReport report(List<GapFinding> findings, String summary, int rejected, String note) {
        return new GapReport(COVERAGE, List.of(PLANNED, PUT), 393, findings, summary, rejected, "api.groq.com · model", note);
    }

    @Test
    void showsSuggestionsWithPriorityLocationAndTechnique() {
        String md = GapMarkdown.render(report(List.of(
                new GapFinding("G01", "YUKSEK", "Geçmiş | tarih", "Satır 93\ndalı", "CalendarServiceTest.past", "SINIR_DEGER"),
                new GapFinding("G02", "DUSUK", "Dolu önbellek", "Savunma", "", "DIGER")), "Takvim riskli.", 1, ""));

        assertThat(md).startsWith("## 🔍 Eksik test analizi")
                .contains("**Sonuç:** ℹ️ 2 eksik test durumu önerildi · _tavsiye niteliğinde, pipeline'ı durdurmaz_")
                .contains("393 mevcut test · api.groq.com · model")
                .contains("| %98,7 | %90,0 | 3 (en önemli 2 tanesi incelendi) |")
                .contains("| 🔴 Yüksek | G01 `CalendarService.planned` | Geçmiş \\| tarih | Satır 93 dalı | "
                        + "`CalendarServiceTest.past` | Sınır değer |")
                .contains("| ⚪ Düşük | G02 `ResilientWeatherService.TtlCache.put` | Dolu önbellek | Savunma |  | Diğer |")
                .contains("> Takvim riskli.")
                .contains("_LLM'in 1 önerisi, verilen eksiklerden birine dayanmadığı, başka bir sınıfın testini önerdiği ya da "
                        + "sınırı aştığı için atıldı._")
                .contains("| G02 | `ResilientWeatherService.TtlCache.put` | 121–130 | 3 | 5 |");
    }

    @Test
    void everyPriorityAndTechniqueHasATurkishLabel() {
        List<GapFinding> findings = List.of(
                new GapFinding("G01", "ORTA", "a", "", "", "DENKLIK_SINIFI"),
                new GapFinding("G01", "ORTA", "b", "", "", "KARAR_TABLOSU"),
                new GapFinding("G01", "ORTA", "c", "", "", "DURUM_GECISI"),
                new GapFinding("G01", "ORTA", "d", "", "", "HATA_DURUMU"),
                new GapFinding("G09", "ORTA", "e", "", "", "DIGER"));

        String md = GapMarkdown.render(report(findings, "", 0, ""));

        assertThat(md).contains("🟠 Orta", "Denklik sınıfı", "Karar tablosu", "Durum geçişi", "Hata durumu", "| G09 |")
                .doesNotContain("atıldı");
    }

    @Test
    void withoutLlmListsGapsAndExplainsWhy() {
        String md = GapMarkdown.render(report(List.of(), "", 0, "LLM_API_KEY tanımlı değil."));

        assertThat(md).contains("ℹ️ 2 testsiz metot listelendi (LLM önerisi yok)", "> LLM_API_KEY tanımlı değil.",
                "<details><summary>Testsiz kalan metotlar").doesNotContain("### Önerilen testler");
    }

    @Test
    void nothingUntestedIsAGoodNews() {
        GapReport report = new GapReport(new CoverageReport(0, 10, 0, 4, List.of()), List.of(), 5, List.of(), "", 0,
                "kapsam raporu", "");

        String md = GapMarkdown.render(report);

        assertThat(md).contains("✅ Testsiz kalan iş mantığı yok", "| %100,0 | %100,0 | 0 |").doesNotContain("<details>");
    }
}
