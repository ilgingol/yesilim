package com.yesilim.agent.scenario;

import java.util.List;

/** LLM'in ürettiği bir test senaryosu. */
public record Scenario(String id, String title, String category, String rationale, List<Step> steps) {

    public Scenario {
        steps = List.copyOf(steps);
    }
}
