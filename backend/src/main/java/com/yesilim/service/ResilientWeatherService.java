package com.yesilim.service;

import com.yesilim.client.WeatherProvider;
import com.yesilim.model.CurrentWeather;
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
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Hata toleranslı hava durumu servisi.
 * <ul>
 *   <li><b>Yedeğe geçiş (fallback):</b> Sağlayıcılar öncelik sırasıyla denenir (OpenWeatherMap → Open-Meteo).
 *       Biri hata verirse sıradakine geçilir; hepsi başarısız olursa boş tahmin döner ve uygulama çalışmaya devam eder.</li>
 *   <li><b>Önbellek:</b> Başarılı yanıtlar konum başına belirli bir süre saklanır (tahmin 30 dk, anlık hava 10 dk).
 *       Sayfa her açıldığında dış servise gidilmez; ücretsiz kullanım sınırları korunur ve yanıt süresi kısalır.
 *       Başarısız sonuçlar önbelleğe alınmaz.</li>
 * </ul>
 */
@Service
public class ResilientWeatherService implements WeatherService {

    private static final Logger log = LoggerFactory.getLogger(ResilientWeatherService.class);
    static final int MAX_CACHE_ENTRIES = 1_000;

    private final List<WeatherProvider> providers;
    private final Clock clock;
    private final TtlCache<List<DailyWeather>> forecastCache;
    private final TtlCache<CurrentWeather> currentCache;

    public ResilientWeatherService(List<WeatherProvider> providers, Clock clock,
                                   @Value("${yesilim.weather.cache-ttl:PT30M}") Duration cacheTtl,
                                   @Value("${yesilim.weather.current-cache-ttl:PT10M}") Duration currentCacheTtl) {
        this.providers = List.copyOf(providers);
        this.clock = clock;
        this.forecastCache = new TtlCache<>(cacheTtl);
        this.currentCache = new TtlCache<>(currentCacheTtl);
        log.info("Hava durumu sağlayıcıları (öncelik sırasıyla): {}", providers.stream()
                .map(p -> p.name() + (p.isEnabled() ? "" : " [devre dışı]"))
                .toList());
    }

    @Override
    public List<DailyWeather> getForecast(Location location) {
        return fetch(location, forecastCache, "Hava tahmini", p -> List.copyOf(p.fetchForecast(location)))
                .orElseGet(() -> {
                    log.error("Hiçbir hava durumu servisine ulaşılamadı; takvim hava durumu olmadan hesaplanacak");
                    return List.of();
                });
    }

    @Override
    public Optional<CurrentWeather> getCurrent(Location location) {
        Optional<CurrentWeather> current = fetch(location, currentCache, "Anlık hava", p -> p.fetchCurrent(location));
        if (current.isEmpty()) {
            log.warn("Anlık hava hiçbir servisten alınamadı ({})", location.cityName());
        }
        return current;
    }

    /** Önbellekte geçerli kayıt varsa onu, yoksa sağlayıcıları sırayla deneyip ilk başarılı sonucu döner. */
    private <T> Optional<T> fetch(Location location, TtlCache<T> cache, String what, Function<WeatherProvider, T> call) {
        String key = cacheKey(location);
        Instant now = clock.instant();
        T cached = cache.get(key, now);
        if (cached != null) {
            return Optional.of(cached);
        }
        for (WeatherProvider provider : providers) {
            if (!provider.isEnabled()) {
                continue;
            }
            try {
                T value = call.apply(provider);
                cache.put(key, value, now);
                log.info("{} {} servisinden alındı ({})", what, provider.name(), location.cityName());
                return Optional.of(value);
            } catch (RuntimeException e) {
                log.warn("{} kullanılamadı, sıradaki sağlayıcı deneniyor: {}", provider.name(), e.getMessage());
            }
        }
        return Optional.empty();
    }

    /** Yakın koordinatlar (yaklaşık 1 km) aynı önbellek kaydını paylaşır. */
    static String cacheKey(Location location) {
        return String.format(Locale.ROOT, "%.2f,%.2f", location.latitude(), location.longitude());
    }

    /** Süreli, boyutu sınırlı önbellek. Başarısız sonuçlar hiç saklanmaz. */
    private static final class TtlCache<T> {

        private record Entry<T>(T value, Instant fetchedAt) {
        }

        private final Duration ttl;
        private final Map<String, Entry<T>> entries = new ConcurrentHashMap<>();

        TtlCache(Duration ttl) {
            this.ttl = ttl;
        }

        T get(String key, Instant now) {
            Entry<T> entry = entries.get(key);
            return entry != null && isFresh(entry, now) ? entry.value() : null;
        }

        void put(String key, T value, Instant now) {
            if (entries.size() >= MAX_CACHE_ENTRIES) {
                entries.values().removeIf(e -> !isFresh(e, now));
                if (entries.size() >= MAX_CACHE_ENTRIES) {
                    entries.clear();
                }
            }
            entries.put(key, new Entry<>(value, now));
        }

        private boolean isFresh(Entry<T> entry, Instant now) {
            return now.isBefore(entry.fetchedAt().plus(ttl));
        }
    }
}
