package com.yesilim.dto.request;

import com.yesilim.model.Location;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Konum değiştirme isteği. Değerler genellikle şehir aramasının sonucundan gelir. */
public record LocationRequest(
        @NotBlank(message = "Şehir adı gerekli")
        @Size(max = 100, message = "Şehir adı en fazla 100 karakter olabilir")
        String cityName,

        @NotNull(message = "Enlem gerekli")
        @DecimalMin(value = "-90", message = "Enlem -90 ile 90 arasında olmalı")
        @DecimalMax(value = "90", message = "Enlem -90 ile 90 arasında olmalı")
        Double latitude,

        @NotNull(message = "Boylam gerekli")
        @DecimalMin(value = "-180", message = "Boylam -180 ile 180 arasında olmalı")
        @DecimalMax(value = "180", message = "Boylam -180 ile 180 arasında olmalı")
        Double longitude) {

    public Location toLocation() {
        return new Location(cityName.trim(), latitude, longitude);
    }
}
