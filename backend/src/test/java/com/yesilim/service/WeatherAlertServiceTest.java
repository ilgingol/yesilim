package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.service.WeatherAlertService.AlertType;
import com.yesilim.service.WeatherAlertService.Severity;
import com.yesilim.service.WeatherAlertService.WeatherAlert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WeatherAlertServiceTest {

    /** Pazartesi. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private final WeatherAlertService service = new WeatherAlertService();

    private static final List<Plant> GARDEN = List.of(
            new Plant("Domates", null, 2, true, TODAY),
            new Plant("Biberiye", null, 7, true, TODAY),
            new Plant("Orkide", null, 7, false, TODAY));

    private static DailyWeather day(int offset, double max, Double min, double rain, Double wind) {
        return new DailyWeather(TODAY.plusDays(offset), max, min, rain, wind);
    }

    private static DailyWeather calm(int offset) {
        return day(offset, 15, 8.0, 0, 10.0);
    }

    @Test
    @DisplayName("Sakin havada uyarı yok")
    void calmWeatherGivesNoAlerts() {
        assertThat(service.alerts(GARDEN, List.of(calm(0), calm(1), calm(2)), TODAY)).isEmpty();
    }

    @Test
    @DisplayName("Dış mekânda bitki yoksa en sert havada bile uyarı yok")
    void noOutdoorPlantsNoAlerts() {
        List<Plant> indoor = List.of(new Plant("Orkide", null, 7, false, TODAY));

        assertThat(service.alerts(indoor, List.of(day(1, 2, -8.0, 40, 90.0)), TODAY)).isEmpty();
        assertThat(service.alerts(GARDEN, List.of(), TODAY)).isEmpty();
    }

    @Test
    @DisplayName("Sıfırın altı don tehlikesi; yalnızca dış mekân bitkileri alfabetik listelenir")
    void frostBelowZeroIsDanger() {
        List<WeatherAlert> alerts = service.alerts(GARDEN, List.of(calm(0), day(1, 4, -3.4, 0, 10.0)), TODAY);

        assertThat(alerts).singleElement().satisfies(alert -> {
            assertThat(alert.type()).isEqualTo(AlertType.FROST);
            assertThat(alert.severity()).isEqualTo(Severity.DANGER);
            assertThat(alert.title()).isEqualTo("Don uyarısı");
            assertThat(alert.date()).isEqualTo(TODAY.plusDays(1));
            assertThat(alert.message()).startsWith("Yarın en düşük -3°C bekleniyor (genellikle sabaha karşı).");
            assertThat(alert.plantNames()).containsExactly("Biberiye", "Domates");
        });
    }

    @Test
    @DisplayName("0–2 °C arası don riski uyarısı; eşiğin hemen üstü uyarı vermez")
    void nearFreezingIsWarning() {
        assertThat(service.alerts(GARDEN, List.of(day(0, 6, 2.0, 0, 5.0)), TODAY))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.severity()).isEqualTo(Severity.WARNING);
                    assertThat(alert.title()).isEqualTo("Don riski");
                    assertThat(alert.message()).startsWith("Bugün en düşük 2°C");
                });
        assertThat(service.alerts(GARDEN, List.of(day(0, 6, 2.1, 0, 5.0)), TODAY)).isEmpty();
    }

    @Test
    @DisplayName("Kavurucu sıcak, fırtına ve sağanak ayrı uyarılar; gün adı Türkçe")
    void heatStormAndHeavyRain() {
        List<WeatherAlert> alerts = service.alerts(GARDEN, List.of(
                calm(0),
                day(1, 36.4, 22.0, 0, 20.0),
                day(2, 25, 15.0, 32.5, 55.0),
                day(3, 24, 14.0, 0, 80.0)), TODAY);

        assertThat(alerts).extracting(WeatherAlert::type)
                .containsExactly(AlertType.HEAT, AlertType.STORM, AlertType.HEAVY_RAIN);
        assertThat(alerts.get(0).message()).startsWith("Yarın 36°C bekleniyor.");
        // fırtına için en erken gün (Çarşamba, 55 km/s) raporlanır, Perşembe'nin daha sert rüzgârı değil
        assertThat(alerts.get(1).severity()).isEqualTo(Severity.WARNING);
        assertThat(alerts.get(1).message()).startsWith("Çarşamba rüzgâr 55 km/s");
        assertThat(alerts.get(2).message()).startsWith("Çarşamba 33 mm yağış");
    }

    @Test
    @DisplayName("Tehlike seviyesindeki uyarılar önce, sonra tarihe göre sıralanır")
    void dangerFirstThenByDate() {
        List<WeatherAlert> alerts = service.alerts(GARDEN, List.of(
                day(0, 20, 10.0, 25, 10.0),
                day(2, 20, 10.0, 0, 90.0)), TODAY);

        assertThat(alerts).extracting(WeatherAlert::type).containsExactly(AlertType.STORM, AlertType.HEAVY_RAIN);
        assertThat(alerts.get(0).severity()).isEqualTo(Severity.DANGER);
    }

    @Test
    @DisplayName("Yalnızca bugünden itibaren 4 gün değerlendirilir; geçmiş ve uzak günler sayılmaz")
    void onlyLooksAheadFourDays() {
        List<DailyWeather> forecast = List.of(
                day(-1, 2, -5.0, 0, 10.0),
                calm(0),
                day(4, 2, -5.0, 0, 10.0));

        assertThat(service.alerts(GARDEN, forecast, TODAY)).isEmpty();
    }

    @Test
    @DisplayName("En düşük sıcaklık ve rüzgârı bilinmeyen tahminde (eski veri) yanlış uyarı üretilmez")
    void missingValuesAreIgnored() {
        assertThat(service.alerts(GARDEN, List.of(new DailyWeather(TODAY, 12, 0)), TODAY)).isEmpty();
    }

    @Test
    void dayNames() {
        assertThat(WeatherAlertService.dayName(TODAY, TODAY)).isEqualTo("Bugün");
        assertThat(WeatherAlertService.dayName(TODAY.plusDays(1), TODAY)).isEqualTo("Yarın");
        assertThat(WeatherAlertService.dayName(TODAY.plusDays(3), TODAY)).isEqualTo("Perşembe");
    }
}
