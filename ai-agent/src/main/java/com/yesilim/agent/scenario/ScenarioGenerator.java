package com.yesilim.agent.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.prompt.PromptLibrary;

import java.time.LocalDate;
import java.util.Map;

/** Uygulamanın belgesini LLM'e verip uç durum senaryoları ürettirir. */
public class ScenarioGenerator {

    private final LlmClient llm;

    public ScenarioGenerator(LlmClient llm) {
        this.llm = llm;
    }

    /** LLM'in ham yanıtı; hem ayrıştırılır hem de yeniden çalıştırmak için dosyaya yazılır. */
    public JsonNode generate(String documentation, int maxScenarios, LocalDate today) {
        String system = PromptLibrary.load("senaryo-uret", Map.of(
                "maxScenarios", String.valueOf(maxScenarios),
                "today", today.toString()));
        return llm.completeJson(system, "# Uygulamanın belgesi\n\n" + documentation);
    }
}
