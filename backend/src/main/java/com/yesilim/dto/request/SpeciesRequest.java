package com.yesilim.dto.request;

import com.yesilim.model.Difficulty;
import com.yesilim.model.LightLevel;
import com.yesilim.model.PlantCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Bahçıvanın katalog türü ekleme/düzenleme isteği. Sınırlar V6'daki veritabanı kısıtlarıyla aynıdır. */
public record SpeciesRequest(
        @NotBlank(message = "Tür adı gerekli") @Size(max = 100, message = "Tür adı en fazla 100 karakter olabilir")
        String commonName,
        @NotBlank(message = "Bilimsel ad gerekli") @Size(max = 150, message = "Bilimsel ad en fazla 150 karakter olabilir")
        String scientificName,
        @NotNull(message = "Kategori gerekli") PlantCategory category,
        @Min(value = 1, message = "Sulama aralığı 1–60 gün olmalı") @Max(value = 60, message = "Sulama aralığı 1–60 gün olmalı")
        int wateringIntervalDays,
        @Min(value = 7, message = "Gübreleme aralığı 7–180 gün olmalı")
        @Max(value = 180, message = "Gübreleme aralığı 7–180 gün olmalı")
        Integer fertilizingIntervalDays,
        @NotNull(message = "Işık ihtiyacı gerekli") LightLevel light,
        @NotNull(message = "Zorluk gerekli") Difficulty difficulty,
        boolean toxicToPets,
        boolean outdoorFriendly,
        @NotBlank(message = "Bakım ipucu gerekli") @Size(max = 300, message = "Bakım ipucu en fazla 300 karakter olabilir")
        String careTip) {
}
