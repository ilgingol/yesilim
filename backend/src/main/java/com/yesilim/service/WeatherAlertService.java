package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Önümüzdeki günlerin tahmininden dış mekân bitkileri için uyarılar üretir (don, kavurucu sıcak, fırtına, sağanak).
 * Saf bir alan sınıfıdır: veritabanı ve ağ erişimi yoktur. Her uyarı türü için yalnızca en erken gün raporlanır.
 * Dış mekânda bitkisi olmayan kullanıcıya uyarı gösterilmez.
 */
@Component
public class WeatherAlertService {

    /** Kaç gün ileriye bakılır (bugün dahil). */
    static final int LOOKAHEAD_DAYS = 4;

    static final double FROST_WARNING_C = 2.0;
    static final double FROST_DANGER_C = 0.0;
    static final double HEAT_DANGER_C = 35.0;
    static final double STORM_WARNING_KMH = 50.0;
    static final double STORM_DANGER_KMH = 75.0;
    static final double HEAVY_RAIN_MM = 20.0;

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    public enum AlertType { FROST, HEAT, STORM, HEAVY_RAIN }

    public enum Severity { WARNING, DANGER }

    public record WeatherAlert(AlertType type, Severity severity, LocalDate date, String title, String message,
                               List<String> plantNames) {
    }

    public List<WeatherAlert> alerts(List<Plant> plants, List<DailyWeather> forecast, LocalDate today) {
        List<String> outdoor = plants.stream().filter(Plant::isOutdoor).map(Plant::getName).sorted().toList();
        if (outdoor.isEmpty() || forecast.isEmpty()) {
            return List.of();
        }
        List<DailyWeather> window = forecast.stream()
                .filter(d -> !d.date().isBefore(today) && d.date().isBefore(today.plusDays(LOOKAHEAD_DAYS)))
                .sorted(Comparator.comparing(DailyWeather::date))
                .toList();

        List<WeatherAlert> alerts = new ArrayList<>();
        first(window, d -> d.minTemperature() != null && d.minTemperature() <= FROST_WARNING_C).ifPresent(d -> alerts.add(
                new WeatherAlert(AlertType.FROST,
                        d.minTemperature() <= FROST_DANGER_C ? Severity.DANGER : Severity.WARNING, d.date(),
                        d.minTemperature() <= FROST_DANGER_C ? "Don uyarısı" : "Don riski",
                        ("%s en düşük %s°C bekleniyor (genellikle sabaha karşı). Dış mekândaki bitkileri içeri alın"
                                + " veya örtün; saksıları duvar dibine çekin.")
                                .formatted(dayName(d.date(), today), format(d.minTemperature())),
                        outdoor)));
        first(window, d -> d.maxTemperature() >= HEAT_DANGER_C).ifPresent(d -> alerts.add(
                new WeatherAlert(AlertType.HEAT, Severity.DANGER, d.date(), "Kavurucu sıcak",
                        "%s %s°C bekleniyor. Bitkileri sabah erken sulayın, öğle güneşinden koruyun."
                                .formatted(dayName(d.date(), today), format(d.maxTemperature())),
                        outdoor)));
        first(window, d -> d.maxWindKmh() != null && d.maxWindKmh() >= STORM_WARNING_KMH).ifPresent(d -> alerts.add(
                new WeatherAlert(AlertType.STORM,
                        d.maxWindKmh() >= STORM_DANGER_KMH ? Severity.DANGER : Severity.WARNING, d.date(), "Fırtına",
                        "%s rüzgâr %s km/s hıza ulaşabilir. Saksıları sabitleyin, asılı bitkileri indirin."
                                .formatted(dayName(d.date(), today), format(d.maxWindKmh())),
                        outdoor)));
        first(window, d -> d.precipitationMm() >= HEAVY_RAIN_MM).ifPresent(d -> alerts.add(
                new WeatherAlert(AlertType.HEAVY_RAIN, Severity.WARNING, d.date(), "Sağanak yağış",
                        "%s %s mm yağış bekleniyor. Saksıların drenajını kontrol edin, tabaklarda su birikmesin."
                                .formatted(dayName(d.date(), today), format(d.precipitationMm())),
                        outdoor)));

        alerts.sort(Comparator.comparing(WeatherAlert::severity, Comparator.reverseOrder())
                .thenComparing(WeatherAlert::date));
        return alerts;
    }

    private static Optional<DailyWeather> first(List<DailyWeather> days, Predicate<DailyWeather> condition) {
        return days.stream().filter(condition).findFirst();
    }

    /** "Bugün", "Yarın" veya gün adı ("Perşembe"). */
    static String dayName(LocalDate date, LocalDate today) {
        if (date.equals(today)) {
            return "Bugün";
        }
        if (date.equals(today.plusDays(1))) {
            return "Yarın";
        }
        return date.getDayOfWeek().getDisplayName(TextStyle.FULL, TURKISH);
    }

    /** Uyarı metinlerinde tam sayıya yuvarlanmış değer ("-3", "42"). */
    private static String format(double value) {
        return String.valueOf(Math.round(value));
    }
}
