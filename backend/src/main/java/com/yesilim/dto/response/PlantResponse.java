package com.yesilim.dto.response;

import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;

import java.time.Instant;
import java.time.LocalDate;

/** API'nin döndürdüğü bitki. Sahibi yanıtta yer almaz. */
public record PlantResponse(Long id, String name, String species, Integer wateringIntervalDays, boolean outdoor,
                            LocalDate lastWatered, Integer fertilizingIntervalDays, LocalDate lastFertilized,
                            Long speciesId, HealthStatus health, Instant photoUpdatedAt) {

    public static PlantResponse of(Plant plant) {
        return new PlantResponse(plant.getId(), plant.getName(), plant.getSpecies(), plant.getWateringIntervalDays(),
                plant.isOutdoor(), plant.getLastWatered(), plant.getFertilizingIntervalDays(), plant.getLastFertilized(),
                plant.getSpeciesId(), plant.getHealth(), plant.getPhotoUpdatedAt());
    }
}
