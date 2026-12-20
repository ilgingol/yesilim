package com.yesilim.service;

import com.yesilim.model.DailyWeather;

import java.util.List;

/** Hava tahmini kaynağı. Testlerde sahte (mock) bir uygulamayla değiştirilir. */
public interface WeatherService {

    /** Önümüzdeki günlerin tahmini. Servise ulaşılamazsa boş liste döner. */
    List<DailyWeather> getForecast();
}
