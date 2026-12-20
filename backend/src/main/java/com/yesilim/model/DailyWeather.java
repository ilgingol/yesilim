package com.yesilim.model;

import java.time.LocalDate;

/** Bir günün hava tahmini: en yüksek sıcaklık (°C) ve toplam yağış (mm). */
public record DailyWeather(LocalDate date, double maxTemperature, double precipitationMm) {
}
