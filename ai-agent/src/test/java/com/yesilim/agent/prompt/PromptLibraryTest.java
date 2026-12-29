package com.yesilim.agent.prompt;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PromptLibraryTest {

    @Test
    void fillsScenarioPromptAndKeepsScenarioPlaceholdersForTheModel() {
        String prompt = PromptLibrary.load("senaryo-uret", Map.of("maxScenarios", "7", "today", "2026-12-24"));

        assertThat(prompt).contains("# Rol", "# Görev", "# Bağlam", "# Kurallar", "# Çıktı biçimi", "# Kabul kriterleri")
                .contains("en fazla 7 test senaryosu", "Bugünün tarihi: 2026-12-24")
                .contains("{myPlantId}", "{otherPlantId}", "{prev.id}")
                .doesNotContain("{{");
    }

    @Test
    void loadsAnalysisPrompt() {
        assertThat(PromptLibrary.load("sonuc-analiz", Map.of())).contains("OLASI_HATA", "BEKLENTI_YANLIS", "BELIRSIZ");
    }

    @Test
    void refusesToSendAPromptWithUnfilledPlaceholders() {
        assertThatThrownBy(() -> PromptLibrary.load("senaryo-uret", Map.of("today", "2026-12-24")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("doldurulmamış");
    }

    @Test
    void reportsMissingPromptFile() {
        assertThatThrownBy(() -> PromptLibrary.load("olmayan", Map.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("olmayan");
    }
}
