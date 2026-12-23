package com.yesilim.weather;

import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.time.Duration;
import java.util.List;

/**
 * Tek bir dış hava durumu servisi. {@link ResilientWeatherService} sağlayıcıları sırayla dener;
 * biri başarısız olursa sıradakine geçer.
 */
public interface WeatherProvider {

    /** Loglarda ve belgelerde görünen ad. */
    String name();

    /** Gerekli yapılandırma (ör. API anahtarı) yoksa sağlayıcı atlanır. */
    default boolean isEnabled() {
        return true;
    }

    /**
     * Günlük tahmini döner.
     *
     * @throws ExternalServiceException servise ulaşılamazsa, hata dönerse veya yanıt kullanılamazsa
     */
    List<DailyWeather> fetchForecast(Location location);

    /**
     * Anlık havayı döner.
     *
     * @throws ExternalServiceException servise ulaşılamazsa, hata dönerse veya yanıt kullanılamazsa
     */
    CurrentWeather fetchCurrent(Location location);

    /**
     * Dış servis yavaşladığında isteklerin uzun süre beklememesi için zaman aşımları.
     * Ana servis cevap vermezse yedek servise birkaç saniye içinde geçilir.
     */
    static SimpleClientHttpRequestFactory requestFactoryWithTimeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }
}
