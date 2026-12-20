package com.yesilim.model;

/**
 * Şu anki hava durumu.
 *
 * @param temperature anlık sıcaklık (°C)
 * @param feelsLike   hissedilen sıcaklık (°C); servis vermezse {@code null}
 * @param windKmh     anlık rüzgâr hızı (km/s); servis vermezse {@code null}
 * @param source      verinin alındığı servis (ör. "Open-Meteo")
 */
public record CurrentWeather(double temperature, Double feelsLike, Double windKmh, String source) {
}
