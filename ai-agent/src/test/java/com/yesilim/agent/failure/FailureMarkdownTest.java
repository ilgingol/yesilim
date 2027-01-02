package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FailureMarkdownTest {

    @TempDir
    Path dir;

    @Test
    void showsCausesThenFailedTestsThenLogExcerpts() {
        FailureEvidence evidence = FailureFixtures.collect(dir);
        FailureReport report = new FailureReport(evidence, List.of("Unit Test"), List.of(
                new FailureCause(List.of("F02", "L01"), "VERITABANI", "YUKSEK", "plant | tablosu yok", "Migration\nyok",
                        "V14'ü düzeltin", "db/migration")), "Kök neden veritabanı.", 1, List.of("F01", "F03"),
                "api.groq.com · model", "");

        String md = FailureMarkdown.render(report);

        assertThat(md).startsWith("## 🩺 Hata analizi\n\n**Sonuç:** 🩺 3 kırılan test · 1 olası neden")
                .contains("Kırılan aşamalar: Unit Test",
                        "Kaynak: 3 JUnit raporu · 2 günlük · api.groq.com · model · 2 gizli değer maskelendi",
                        "| 🔴 Yüksek | **plant \\| tablosu yok**<br>Migration yok | Veritabanı | F02, L01 | "
                                + "V14'ü düzeltin<br>`db/migration` |",
                        "> Kök neden veritabanı.",
                        "_Hiçbir nedenin açıklamadığı kırılan test: F01, F03._",
                        "_LLM'in 1 önerisi",
                        "| F02 | Integration Test | `PlantApiIT.createsPlant` | İstisna | Veritabanı |",
                        "| F03 | Unit Test | `CalendarServiceTest.plannedSkipsPastDays` | Doğrulama | Beklenen sonuç tutmadı |",
                        "<details><summary>Günlüklerden hata satırları</summary>",
                        "**L02 · Build.log** (Build, 0 hata satırı)")
                .doesNotContain(FailureFixtures.DB_PASSWORD, FailureFixtures.TOKEN);
        assertThat(md.indexOf("### Olası nedenler")).isLessThan(md.indexOf("### Kırılan testler"));
    }

    @Test
    void showsTheCodeChangeBeforeTheLogs() {
        FailureReport report = new FailureReport(FailureFixtures.collectWithChanges(dir), List.of("Unit Test"),
                List.of(new FailureCause(List.of("F03", "D01"), "KOD_HATASI", "YUKSEK", "Eşik kaydı", "", "", "")),
                "", 0, List.of(), "api.groq.com · model", "");

        String md = FailureMarkdown.render(report);

        assertThat(md).contains("· 4 değişen dosya ·", "| F03, D01 |",
                        "<details><summary>Bu çalıştırmadaki kod değişikliği</summary>",
                        "**D01 · `backend/src/main/java/com/yesilim/service/WateringScheduler.java`** (uygulama kodu, +2 −1)",
                        "```diff\n@@ -77,5 +77,5 @@", "_2 dosya daha değişti")
                .doesNotContain(FailureFixtures.DB_PASSWORD);
        assertThat(md.indexOf("Bu çalıştırmadaki kod değişikliği")).isLessThan(md.indexOf("Günlüklerden hata satırları"));
    }

    @Test
    void withoutLlmShowsTheEvidenceAndTheReason() {
        FailureReport report = new FailureReport(FailureFixtures.collect(dir), List.of(), List.of(), "", 0, List.of(),
                "LLM yok", "LLM_API_KEY tanımlı değil.");

        String md = FailureMarkdown.render(report);

        assertThat(md).contains("**Sonuç:** 🩺 3 kırılan test (LLM yorumu yok)", "> LLM_API_KEY tanımlı değil.",
                "### Kırılan testler").doesNotContain("### Olası nedenler", "Kırılan aşamalar", "Hiçbir nedenin",
                "değişen dosya", "kod değişikliği");
    }

    @Test
    void logsWithoutFailedTestsAndCodeFencesInsideLogsAreHandled() {
        FailureEvidence evidence = new FailureEvidence(List.of(), 0, List.of(new LogExcerpt("L01", "Build", "Build.log", 1,
                "```\nERROR x\n")), 0, 0);
        FailureReport report = new FailureReport(evidence, List.of(), List.of(), "", 0, List.of(), "LLM yok", "");

        String md = FailureMarkdown.render(report);

        assertThat(md).contains("Kırılan test yok, 1 günlükte hata satırı (LLM yorumu yok)", "'''\nERROR x")
                .doesNotContain("### Kırılan testler", "gizli değer");
    }

    @Test
    void manyFailedTestsAreSummarised() {
        FailureEvidence evidence = new FailureEvidence(List.of(new FailedTest("F01", "Unit Test", "A", "b", false,
                "m".repeat(300), "")), 40, List.of(), 1, 0);
        String md = FailureMarkdown.render(new FailureReport(evidence, List.of(), List.of(), "", 0, List.of(), "LLM yok",
                ""));

        assertThat(md).contains("_39 kırılan test daha var", "m".repeat(159) + "…").doesNotContain("m".repeat(160));
    }

    @Test
    void emptyEvidenceSaysSo() {
        FailureReport report = new FailureReport(new FailureEvidence(List.of(), 0, List.of(), 0, 0), List.of("Build"),
                List.of(), "", 0, List.of(), "kanıt yok", "Kanıt bulunamadı.");

        assertThat(FailureMarkdown.render(report)).contains("ℹ️ Kırılan test ya da hata satırı bulunamadı",
                "Kırılan aşamalar: Build", "> Kanıt bulunamadı.").doesNotContain("<details>");
    }
}
