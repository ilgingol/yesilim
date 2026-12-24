package com.yesilim.dto.response;

import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.WateringPlan;
import com.yesilim.service.PlantService.PlantWithPlan;

/** Bitki listesindeki satır: bitki, sulama planı ve (takip ediliyorsa) gübreleme planı. */
public record PlantWithPlanResponse(PlantResponse plant, WateringPlan plan, FertilizingPlan fertilizing) {

    public static PlantWithPlanResponse of(PlantWithPlan item) {
        return new PlantWithPlanResponse(PlantResponse.of(item.plant()), item.plan(), item.fertilizing());
    }
}
