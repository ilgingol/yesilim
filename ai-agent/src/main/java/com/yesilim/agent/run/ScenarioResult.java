package com.yesilim.agent.run;

import com.yesilim.agent.oracle.Finding;
import com.yesilim.agent.scenario.Scenario;

import java.util.List;

/** Bir senaryonun bütün adımlarının sonucu. */
public record ScenarioResult(Scenario scenario, List<StepResult> steps) {

    public ScenarioResult {
        steps = List.copyOf(steps);
    }

    public boolean hasCritical() {
        return steps.stream().anyMatch(StepResult::hasCritical);
    }

    public boolean hasWarning() {
        return steps.stream().flatMap(s -> s.findings().stream()).anyMatch(f -> !f.isCritical());
    }

    public List<Finding> findings() {
        return steps.stream().flatMap(s -> s.findings().stream()).toList();
    }
}
