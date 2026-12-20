package com.yesilim.weather;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hata toleranslı hava durumu servisi.
 * <ul>
 *   <li><b>Yedeğe geçiş (fallback):</b> Sağlayıcılar öncelik sırasıyla denenir (OpenWeatherMap → Open-Meteo).
 *       Biri hata verirse sıradakine geçilir; hepsi başarısız olursa boş tahmin döner ve uygulama çalışmaya devam eder.</li>
 *   <li><b>Önbellek:</b> Başarılı yanıtlar konum başına belirli bir süre saklanır. Sayfa her açıldığında dış servise
 *       gidilmez; ücretsiz kullanım sınırları korunur ve yanıt süresi kısalır. Başarısız sonuçlar önbelleğe alınmaz.</li>
 * </ul>
 */
@Service
public class ResilientWeatherService implements WeatherService {

    private static final Logger log = LoggerFactory.getLogger(ResilientWeatherService.class);
    static final int MAX_CACHE_ENTRIES = 1_000;

    private final List<WeatherProvider> providers;
    private final Clock clock;
    private final Duration cacheTtl;
    private final Map<String, CachedForecast> cache = new ConcurrentHashMap<>();

    private record CachedForecast(List<DailyWeather> forecast, String provider, Instant fetchedAt) {
    }

    public ResilientWeatherService(List<WeatherProvider> providers, Clock clock,
                                   @Value("${yesilim.weather.cache-ttl:PT30M}") Duration cacheTtl) {
        this.providers = List.copyOf(providers);
        this.clock = clock;
        this.cacheTtl = cacheTtl;
        log.info("Hava durumu sağlayıcıları (öncelik sırasıyla): {}", providers.stream()
                .map(p -> p.name() + (p.isEnabled() ? "" : " [devre dışı]"))
                .toList());
    }

    @Override
    public List<DailyWeather> getForecast(Location location) {
        String key = cacheKey(location);
        Instant now = clock.instant();
        CachedForecast cached = cache.get(key);
        if (cached != null && now.isBefore(cached.fetchedAt().plus(cacheTtl))) {
            return cached.forecast();
        }

        for (WeatherProvider provider : providers) {
            if (!provider.isEnabled()) {
                continue;
            }
            try {
                List<DailyWeather> forecast = List.copyOf(provider.fetchForecast(location));
                store(key, new CachedForecast(forecast, provider.name(), now));
                log.info("Hava tahmini {} servisinden alındı ({}, {} gün)", provider.name(), location.cityName(), forecast.size());
                return forecast;
            } catch (RuntimeException e) {
                log.warn("{} kullanılamadı, sıradaki sağlayıcı deneniyor: {}", provider.name(), e.getMessage());
            }
        }
        log.error("Hiçbir hava durumu servisine ulaşılamadı; takvim hava durumu olmadan hesaplanacak");
        return List.of();
    }

    /** Yakın koordinatlar (yaklaşık 1 km) aynı önbellek kaydını paylaşır. */
    static String cacheKey(Location location) {
        return String.format(Locale.ROOT, "%.2f,%.2f", location.latitude(), location.longitude());
    }

    private void store(String key, CachedForecast value) {
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            Instant now = clock.instant();
            cache.values().removeIf(c -> !now.isBefore(c.fetchedAt().plus(cacheTtl)));
            if (cache.size() >= MAX_CACHE_ENTRIES) {
                cache.clear();
            }
        }
        cache.put(key, value);
    }
}
