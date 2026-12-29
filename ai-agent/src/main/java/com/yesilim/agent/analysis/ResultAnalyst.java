package com.yesilim.agent.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.agent.llm.JsonText;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.prompt.PromptLibrary;
import com.yesilim.agent.run.ScenarioResult;
import com.yesilim.agent.run.StepResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Beklenen durum kodunu almayan adımları LLM'e yorumlatır: gerçek bir hata mı, senaryonun yanlış beklentisi mi?
 * Yorum yalnızca rapora yazılır; pipeline'ın kararını kurallar verir.
 */
public class ResultAnalyst {

    private static final Set<String> VERDICTS = Set.of("OLASI_HATA", "BEKLENTI_YANLIS", "BELIRSIZ");

    private final LlmClient llm;

    public ResultAnalyst(LlmClient llm) {
        this.llm = llm;
    }

    public Analysis analyze(List<ScenarioResult> results, String documentation) {
        List<StepResult> unexpected = results.stream().flatMap(r -> r.steps().stream())
                .filter(s -> s.status() != s.step().expectStatus()).toList();
        if (unexpected.isEmpty()) {
            return Analysis.NONE;
        }
        StringBuilder message = new StringBuilder("# Beklenmeyen sonuçlar\n\n");
        for (ScenarioResult result : results) {
            for (StepResult step : result.steps()) {
                if (unexpected.contains(step)) {
                    message.append("- ").append(step.ref()).append(" (").append(result.scenario().title()).append("): ")
                            .append(step.step().actor()).append(' ').append(step.step().method()).append(' ')
                            .append(step.resolvedPath())
                            .append(step.step().body() == null ? "" : " gövde " + step.step().body())
                            .append(" → beklenen ").append(step.step().expectStatus()).append(", gelen ").append(step.status())
                            .append(". Yanıt: ").append(step.bodyExcerpt()).append('\n');
                }
            }
        }
        message.append("\n# Uygulamanın belgesi\n\n").append(documentation);
        JsonNode root = llm.completeJson(PromptLibrary.load("sonuc-analiz", Map.of()), message.toString());
        List<Review> reviews = new ArrayList<>();
        for (JsonNode review : JsonText.requireArray(root, "reviews")) {
            String verdict = review.path("verdict").asText("BELIRSIZ");
            reviews.add(new Review(review.path("ref").asText(), VERDICTS.contains(verdict) ? verdict : "BELIRSIZ",
                    review.path("explanation").asText("")));
        }
        return new Analysis(reviews, root.path("summary").asText(""));
    }
}
