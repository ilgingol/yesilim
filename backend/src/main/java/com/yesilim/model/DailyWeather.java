package com.yesilim.model;

import java.time.LocalDate;

/**
 * Bir günün hava tahmini.
 *
 * @param maxTemperature  en yüksek sıcaklık (°C)
 * @param minTemperature  en düşük sıcaklık (°C); servis vermezse {@code null}
 * @param precipitationMm toplam yağış (mm, yağmur + kar)
 * @param maxWindKmh      en yüksek rüzgâr hızı (km/s); servis vermezse {@code null}
 */
public record DailyWeather(LocalDate date, double maxTemperature, Double minTemperature, double precipitationMm,
                           Double maxWindKmh) {

    /** Yalnızca sıcaklık ve yağış bilinen tahmin (ör. testlerde). */
    public DailyWeather(LocalDate date, double maxTemperature, double precipitationMm) {
        this(date, maxTemperature, null, precipitationMm, null);
    }
}
