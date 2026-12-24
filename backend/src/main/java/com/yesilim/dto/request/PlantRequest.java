package com.yesilim.dto.request;

import com.yesilim.model.Plant;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Bitki ekleme ve güncelleme isteği. Yalnızca kullanıcının değiştirebileceği alanları içerir: kimlik, sahip, sağlık
 * durumu ve fotoğraf zamanı istekle gönderilse bile yok sayılır (bunlar sunucu tarafında ya da kendi uçlarında
 * değişir).
 */
public record PlantRequest(
        @NotBlank(message = "Bitki adı boş olamaz")
        @Size(max = 100, message = "Bitki adı en fazla 100 karakter olabilir")
        String name,
        @Size(max = 150, message = "Tür adı en fazla 150 karakter olabilir")
        String species,
        @NotNull
        @Min(value = 1, message = "Sulama aralığı en az 1 gün olmalı")
        @Max(value = 60, message = "Sulama aralığı en fazla 60 gün olabilir")
        Integer wateringIntervalDays,
        boolean outdoor,
        @NotNull(message = "Son sulama tarihi gerekli")
        @PastOrPresent(message = "Son sulama tarihi gelecekte olamaz")
        LocalDate lastWatered,
        @Min(value = 7, message = "Gübreleme aralığı en az 7 gün olmalı")
        @Max(value = 180, message = "Gübreleme aralığı en fazla 180 gün olabilir")
        Integer fertilizingIntervalDays,
        @PastOrPresent(message = "Son gübreleme tarihi gelecekte olamaz")
        LocalDate lastFertilized,
        Long speciesId) {

    /** İstekteki değerlerle, henüz kaydedilmemiş bir bitki. */
    public Plant toPlant() {
        Plant plant = new Plant(name, species, wateringIntervalDays, outdoor, lastWatered);
        plant.setFertilizingIntervalDays(fertilizingIntervalDays);
        plant.setLastFertilized(lastFertilized);
        plant.setSpeciesId(speciesId);
        return plant;
    }
}
