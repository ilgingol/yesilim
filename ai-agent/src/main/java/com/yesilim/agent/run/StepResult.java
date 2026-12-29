package com.yesilim.agent.run;

import com.yesilim.agent.oracle.Finding;
import com.yesilim.agent.scenario.Step;

import java.util.List;

/**
 * Bir adımın sonucu.
 *
 * @param ref          adımın kimliği (ör. {@code S03#2}); raporda ve LLM analizinde kullanılır
 * @param resolvedPath yer tutucuları doldurulmuş yol
 * @param bodyExcerpt  yanıtın ilk kısmı; token'lar maskelenmiş
 */
public record StepResult(String ref, Step step, String resolvedPath, int status, long durationMillis,
                         String bodyExcerpt, List<Finding> findings) {

    public StepResult {
        findings = List.copyOf(findings);
    }

    public boolean hasCritical() {
        return findings.stream().anyMatch(Finding::isCritical);
    }
}
