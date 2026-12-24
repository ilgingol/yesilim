package com.yesilim.service;

import com.yesilim.client.WeatherProvider;
import com.yesilim.exception.ExternalServiceException;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ResilientWeatherServiceTest {

    private static final Location ISTANBUL = Location.DEFAULT;
    private static final List<DailyWeather> PRIMARY_FORECAST = List.of(new DailyWeather(LocalDate.of(2026, 6, 10), 25, 0));
    private static final List<DailyWeather> BACKUP_FORECAST = List.of(new DailyWeather(LocalDate.of(2026, 6, 10), 24, 1));

    /** Çağrı sayısını tutan, istenirse hata veren sahte sağlayıcı. */
    private static final class FakeProvider implements WeatherProvider {
        private final String name;
        private final boolean enabled;
        private final List<DailyWeather> forecast;
        private boolean failing;
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger currentCalls = new AtomicInteger();

        FakeProvider(String name, boolean enabled, List<DailyWeather> forecast) {
            this.name = name;
            this.enabled = enabled;
            this.forecast = forecast;
        }

        @Override
        public String name() { return name; }

        @Override
        public boolean isEnabled() { return enabled; }

        @Override
        public List<DailyWeather> fetchForecast(Location location) {
            calls.incrementAndGet();
            if (failing) {
                throw new ExternalServiceException(name, "servis çöktü");
            }
            return forecast;
        }

        @Override
        public CurrentWeather fetchCurrent(Location location) {
            currentCalls.incrementAndGet();
            if (failing) {
                throw new ExternalServiceException(name, "servis çöktü");
            }
            return new CurrentWeather(forecast.getFirst().maxTemperature() - 10, null, null, name);
        }
    }

    /** Testin ilerletebildiği saat; önbellek süresinin dolmasını beklemeden denemek için. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-06-10T09:00:00Z");

        void advance(Duration duration) { now = now.plus(duration); }

        @Override
        public ZoneId getZone() { return ZoneOffset.UTC; }

        @Override
        public Clock withZone(ZoneId zone) { return this; }

        @Override
        public Instant instant() { return now; }
    }

    private final FakeProvider primary = new FakeProvider("Ana", true, PRIMARY_FORECAST);
    private final FakeProvider backup = new FakeProvider("Yedek", true, BACKUP_FORECAST);
    private final MutableClock clock = new MutableClock();

    private ResilientWeatherService service(WeatherProvider... providers) {
        return new ResilientWeatherService(List.of(providers), clock, Duration.ofMinutes(30), Duration.ofMinutes(10));
    }

    @Test
    void usesPrimaryProviderWhenItWorks() {
        assertThat(service(primary, backup).getForecast(ISTANBUL)).isEqualTo(PRIMARY_FORECAST);
        assertThat(backup.calls).hasValue(0);
    }

    @Test
    void fallsBackToNextProviderWhenPrimaryFails() {
        primary.failing = true;

        assertThat(service(primary, backup).getForecast(ISTANBUL)).isEqualTo(BACKUP_FORECAST);
        assertThat(primary.calls).hasValue(1);
        assertThat(backup.calls).hasValue(1);
    }

    @Test
    void returnsEmptyForecastWhenAllProvidersFail() {
        primary.failing = true;
        backup.failing = true;

        assertThat(service(primary, backup).getForecast(ISTANBUL)).isEmpty();
    }

    @Test
    void disabledProviderIsSkipped() {
        FakeProvider withoutKey = new FakeProvider("Anahtarsız", false, PRIMARY_FORECAST);

        assertThat(service(withoutKey, backup).getForecast(ISTANBUL)).isEqualTo(BACKUP_FORECAST);
        assertThat(withoutKey.calls).hasValue(0);
    }

    @Test
    void cachedForecastIsReusedUntilItExpires() {
        ResilientWeatherService service = service(primary, backup);

        service.getForecast(ISTANBUL);
        clock.advance(Duration.ofMinutes(29));
        service.getForecast(ISTANBUL);
        assertThat(primary.calls).hasValue(1);

        clock.advance(Duration.ofMinutes(2));
        service.getForecast(ISTANBUL);
        assertThat(primary.calls).hasValue(2);
    }

    @Test
    void failuresAreNotCached() {
        primary.failing = true;
        backup.failing = true;
        ResilientWeatherService service = service(primary, backup);
        service.getForecast(ISTANBUL);

        primary.failing = false;

        assertThat(service.getForecast(ISTANBUL)).isEqualTo(PRIMARY_FORECAST);
    }

    @Test
    void differentCitiesAreCachedSeparately() {
        ResilientWeatherService service = service(primary);

        service.getForecast(ISTANBUL);
        service.getForecast(new Location("Ankara", 39.92, 32.85));

        assertThat(primary.calls).hasValue(2);
    }

    @Test
    void currentWeatherFallsBackToNextProvider() {
        primary.failing = true;

        assertThat(service(primary, backup).getCurrent(ISTANBUL))
                .hasValueSatisfying(c -> assertThat(c.source()).isEqualTo("Yedek"));
    }

    @Test
    void currentWeatherIsEmptyWhenAllProvidersFail() {
        primary.failing = true;
        backup.failing = true;

        assertThat(service(primary, backup).getCurrent(ISTANBUL)).isEmpty();
    }

    @Test
    void currentWeatherHasShorterCacheThanForecast() {
        ResilientWeatherService service = service(primary);

        service.getForecast(ISTANBUL);
        service.getCurrent(ISTANBUL);
        clock.advance(Duration.ofMinutes(11));
        service.getForecast(ISTANBUL);
        service.getCurrent(ISTANBUL);

        assertThat(primary.calls).hasValue(1);
        assertThat(primary.currentCalls).hasValue(2);
    }

    @Test
    void nearbyCoordinatesShareCacheKey() {
        assertThat(ResilientWeatherService.cacheKey(new Location("A", 41.0101, 28.9801)))
                .isEqualTo(ResilientWeatherService.cacheKey(new Location("B", 41.0149, 28.9849)));
    }
}
