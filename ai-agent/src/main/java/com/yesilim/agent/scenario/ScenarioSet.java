package com.yesilim.agent.scenario;

import java.util.List;

/**
 * Ayrıştırılmış senaryolar.
 *
 * @param accepted çalıştırılacak senaryolar
 * @param rejected kurallara uymadığı için çalıştırılmayanlar ve nedenleri (raporda gösterilir)
 */
public record ScenarioSet(List<Scenario> accepted, List<String> rejected) {

    public ScenarioSet {
        accepted = List.copyOf(accepted);
        rejected = List.copyOf(rejected);
    }
}
