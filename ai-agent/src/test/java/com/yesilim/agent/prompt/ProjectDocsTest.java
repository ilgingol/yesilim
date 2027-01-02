package com.yesilim.agent.prompt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectDocsTest {

    /** Gerçek belge: bir bölümün adı değişirse ajan bağlamsız kalmasın diye test kırılır. */
    @Test
    void realArchitectureDocumentHasEverySectionTheAgentNeeds() {
        String context = ProjectDocs.forScenarios(Path.of("../docs/MIMARI.md"));

        ProjectDocs.SECTIONS.forEach(title -> assertThat(context).contains("## " + title));
        assertThat(context).contains("/api/plants/{id}", "RFC 7807").doesNotContain("## Arayüz");
    }

    /** Belge büyüdükçe bağlam LLM'in tek istek sınırını aşmasın (aşarsa CI'da senaryo hiç üretilmez). */
    @Test
    void scenarioContextStaysWithinTheLlmRequestBudget() {
        String context = ProjectDocs.forScenarios(Path.of("../docs/MIMARI.md"));

        assertThat(context).hasSizeLessThanOrEqualTo(ProjectDocs.SCENARIO_BUDGET)
                .contains("### İstek gövdeleri", "`wateringIntervalDays`*", "Kullanıcı (`USER`)")
                .doesNotContain("Girişte rol seçimi");
    }

    @Test
    void summaryOnlySectionKeepsTheFirstTable() {
        String section = "## Roller\n\n| Rol | Yetki |\n|---|---|\n| A | b |\n\n| Konu | Karar |\n|---|---|\n| X | y |";

        assertThat(ProjectDocs.firstTable(section)).isEqualTo("## Roller\n\n| Rol | Yetki |\n|---|---|\n| A | b |");
        assertThat(ProjectDocs.firstTable("## Roller\nmetin")).isEqualTo("## Roller\nmetin");
        assertThat(ProjectDocs.firstTable("## Roller\n\n| A |\n|---|")).isEqualTo("## Roller\n\n| A |\n|---|");
    }

    @Test
    void gapAnalysisGetsOnlyRulesAndSecurityNotTheApiTable() {
        String context = ProjectDocs.forGapAnalysis(Path.of("../docs/MIMARI.md"));

        assertThat(context).contains("## Güvenlik", "## Sulama kuralları", "## Gübreleme kuralları", "## Bahçıvana sor")
                .doesNotContain("## REST API", "## Roller");
    }

    @Test
    void sectionEndsAtTheNextHeading() {
        String markdown = "# Belge\n\n## Bir\nbirinci\n### Alt\nalt\n\n## İki\nikinci\n";

        assertThat(ProjectDocs.section(markdown, "Bir")).isEqualTo("## Bir\nbirinci\n### Alt\nalt");
        assertThat(ProjectDocs.section(markdown, "İki")).isEqualTo("## İki\nikinci");
    }

    @Test
    void missingSectionIsAnError(@TempDir Path dir) throws IOException {
        Path docs = Files.writeString(dir.resolve("MIMARI.md"), "## Güvenlik\nmetin\r\n");

        assertThatThrownBy(() -> ProjectDocs.forScenarios(docs))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Roller");
    }

    @Test
    void missingFileIsAnError(@TempDir Path dir) {
        assertThatThrownBy(() -> ProjectDocs.forScenarios(dir.resolve("yok.md")))
                .isInstanceOf(UncheckedIOException.class).hasMessageContaining("okunamadı");
    }
}
