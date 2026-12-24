package com.yesilim.dto.response;

import com.yesilim.model.Difficulty;
import com.yesilim.model.LightLevel;
import com.yesilim.model.PlantCategory;
import com.yesilim.model.PlantSpecies;

/** Katalogdaki bir bitki türü ve önerilen bakım profili. */
public record SpeciesResponse(Long id, String slug, String commonName, String scientificName, PlantCategory category,
                              int wateringIntervalDays, Integer fertilizingIntervalDays, LightLevel light,
                              Difficulty difficulty, boolean toxicToPets, boolean outdoorFriendly, String careTip) {

    public static SpeciesResponse of(PlantSpecies species) {
        return new SpeciesResponse(species.getId(), species.getSlug(), species.getCommonName(),
                species.getScientificName(), species.getCategory(), species.getWateringIntervalDays(),
                species.getFertilizingIntervalDays(), species.getLight(), species.getDifficulty(),
                species.isToxicToPets(), species.isOutdoorFriendly(), species.getCareTip());
    }
}
