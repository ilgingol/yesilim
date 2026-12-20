package com.yesilim.weather;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;

import java.util.List;

/** Uygulamanın hava tahmini kaynağı. Testlerde sahte (mock) bir uygulamayla değiştirilir. */
public interface WeatherService {

    /**
     * Verilen konum için önümüzdeki günlerin günlük tahmini.
     * Hiçbir hava servisine ulaşılamazsa hata fırlatmaz, boş liste döner;
     * takvim bu durumda hava durumu olmadan hesaplanır.
     */
    List<DailyWeather> getForecast(Location location);
}
