package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WateringSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private final WateringScheduler scheduler = new WateringScheduler();

    private static Plant plant(int intervalDays, boolean outdoor, LocalDate lastWatered) {
        return new Plant("Test", null, intervalDays, outdoor, lastWatered);
    }

    private static DailyWeather weather(LocalDate date, double temp, double rain) {
        return new DailyWeather(date, temp, rain);
    }

    @Test
    @DisplayName("Hava durumu yoksa: son sulama + aralık")
    void normalScheduleWithoutForecast() {
        WateringPlan plan = scheduler.plan(plant(3, false, TODAY), List.of(), TODAY);

        assertThat(plan.nextWatering()).isEqualTo(TODAY.plusDays(3));
        assertThat(plan.reason()).isEqualTo("Normal sulama takvimi");
        assertThat(plan.cause()).isEqualTo(WateringPlan.Cause.NORMAL);
    }

    @Test
    @DisplayName("Sulama günü geçmişse bugün sulanmalı")
    void overdueIsToday() {
        WateringPlan plan = scheduler.plan(plant(2, false, TODAY.minusDays(5)), List.of(), TODAY);

        assertThat(plan.nextWatering()).isEqualTo(TODAY);
        assertThat(plan.reason()).contains("gecikti");
        assertThat(plan.cause()).isEqualTo(WateringPlan.Cause.OVERDUE);
        assertThat(plan.overdue()).isTrue();
    }

    @Test
    @DisplayName("Dış mekân bitkisi: yağmurlu günde sulama ertelenir")
    void outdoorPostponedOnRain() {
        LocalDate base = TODAY.plusDays(3);
        List<DailyWeather> forecast = List.of(weather(base, 20, 12.0));

        WateringPlan plan = scheduler.plan(plant(3, true, TODAY), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(base.plusDays(1));
        assertThat(plan.reason()).contains("Yağmur").contains("1 gün");
        assertThat(plan.cause()).isEqualTo(WateringPlan.Cause.RAIN);
    }

    @Test
    @DisplayName("Art arda yağmurlu günlerde her gün için ertelenir")
    void consecutiveRainyDays() {
        LocalDate base = TODAY.plusDays(2);
        List<DailyWeather> forecast = List.of(
                weather(base, 18, 8),
                weather(base.plusDays(1), 18, 6),
                weather(base.plusDays(2), 18, 0));

        WateringPlan plan = scheduler.plan(plant(2, true, TODAY), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(base.plusDays(2));
        assertThat(plan.reason()).contains("2 gün");
    }

    @Test
    @DisplayName("İç mekân bitkisi yağmurdan etkilenmez")
    void indoorIgnoresRain() {
        LocalDate base = TODAY.plusDays(3);
        List<DailyWeather> forecast = List.of(weather(base, 20, 30));

        WateringPlan plan = scheduler.plan(plant(3, false, TODAY), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(base);
    }

    @Test
    @DisplayName("Eşiğin altındaki yağış ertelemeye yol açmaz")
    void lightRainDoesNotPostpone() {
        LocalDate base = TODAY.plusDays(3);
        List<DailyWeather> forecast = List.of(weather(base, 20, WateringScheduler.RAIN_THRESHOLD_MM - 0.1));

        WateringPlan plan = scheduler.plan(plant(3, true, TODAY), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(base);
    }

    @Test
    @DisplayName("Sıcak havada sulama bir gün öne çekilir")
    void heatBringsForward() {
        LocalDate base = TODAY.plusDays(3);
        List<DailyWeather> forecast = List.of(weather(base.minusDays(1), 34, 0));

        WateringPlan plan = scheduler.plan(plant(3, false, TODAY), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(base.minusDays(1));
        assertThat(plan.reason()).contains("Sıcak");
        assertThat(plan.cause()).isEqualTo(WateringPlan.Cause.HEAT);
    }

    @Test
    @DisplayName("Sıcak hava sulamayı bugünden önceye çekemez")
    void heatNeverBeforeToday() {
        // Temel tarih bugün; bir gün öncesi dün olur, bu yüzden öne çekilmemeli
        List<DailyWeather> forecast = List.of(weather(TODAY.minusDays(1), 40, 0));

        WateringPlan plan = scheduler.plan(plant(3, false, TODAY.minusDays(3)), forecast, TODAY);

        assertThat(plan.nextWatering()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("Kışın sulama aralığı uzar ve nedeni yazılır")
    void winterStretchesInterval() {
        WateringPlan plan = scheduler.plan(plant(4, false, TODAY), List.of(), TODAY, Season.WINTER);

        assertThat(plan.nextWatering()).isEqualTo(TODAY.plusDays(6));
        assertThat(plan.reason()).isEqualTo("Kış dönemi: sulama aralığı 4 yerine 6 gün");
        assertThat(plan.cause()).isEqualTo(WateringPlan.Cause.SEASON);
        assertThat(plan.overdue()).isFalse();
    }

    @Test
    @DisplayName("Yazın sulama aralığı kısalır; gecikme kısalmış aralığa göre hesaplanır")
    void summerShortensInterval() {
        assertThat(scheduler.plan(plant(10, false, TODAY), List.of(), TODAY, Season.SUMMER).nextWatering())
                .isEqualTo(TODAY.plusDays(8));
        assertThat(scheduler.plan(plant(10, false, TODAY.minusDays(9)), List.of(), TODAY, Season.SUMMER).overdue())
                .isTrue();
    }

    @Test
    @DisplayName("Aralığı değişmeyen mevsimde normal takvim; hava kuralları mevsimle birlikte işler")
    void neutralSeasonAndWeatherRulesCombine() {
        assertThat(scheduler.plan(plant(3, false, TODAY), List.of(), TODAY, Season.SPRING).reason())
                .isEqualTo("Normal sulama takvimi");
        List<DailyWeather> rain = List.of(weather(TODAY.plusDays(6), 10, 12));
        WateringPlan plan = scheduler.plan(plant(4, true, TODAY), rain, TODAY, Season.WINTER);
        assertThat(plan.nextWatering()).isEqualTo(TODAY.plusDays(7));
        assertThat(plan.reason()).contains("Yağmur");
    }

    @Test
    @DisplayName("Günlük sulanan bitki kışın bile en az 1 gün aralıkla kalır, yazın 0'a düşmez")
    void intervalNeverBelowOneDay() {
        assertThat(Season.SUMMER.adjust(1)).isEqualTo(1);
        assertThat(Season.WINTER.adjust(1)).isEqualTo(2);
    }

    /**
     * Sınır değer analizi: kural eşikte değişir, bu yüzden eşiğin hemen altı ve tam kendisi denenir.
     * Yağış ≥ 5 mm ise dış mekân bitkisinin sulaması ertelenir; önceki gün en yüksek sıcaklık ≥ 30°C ise öne çekilir.
     */
    @ParameterizedTest(name = "yağış {0} mm → ertelenir mi: {1}")
    @CsvSource({"4.9, false", "5.0, true"})
    @DisplayName("Sınır değer: yağmur eşiğinin hemen altı ertelemez, tam eşik erteler")
    void rainThresholdBoundary(double rainMm, boolean postponed) {
        LocalDate base = TODAY.plusDays(3);
        WateringPlan plan = scheduler.plan(plant(3, true, TODAY), List.of(weather(base, 20, rainMm)), TODAY);

        assertThat(plan.cause()).isEqualTo(postponed ? WateringPlan.Cause.RAIN : WateringPlan.Cause.NORMAL);
    }

    @ParameterizedTest(name = "önceki gün {0}°C → öne çekilir mi: {1}")
    @CsvSource({"29.9, false", "30.0, true"})
    @DisplayName("Sınır değer: sıcaklık eşiğinin hemen altı öne çekmez, tam eşik öne çeker")
    void heatThresholdBoundary(double maxTemperature, boolean broughtForward) {
        LocalDate base = TODAY.plusDays(3);
        WateringPlan plan = scheduler.plan(plant(3, false, TODAY), List.of(weather(base.minusDays(1), maxTemperature, 0)),
                TODAY);

        assertThat(plan.cause()).isEqualTo(broughtForward ? WateringPlan.Cause.HEAT : WateringPlan.Cause.NORMAL);
    }

    /**
     * Karar tablosu: dört koşulun sulama kararına etkisi. Gecikme varsa diğer koşullara bakılmaz ("-": önemsiz).
     * Tablo kuralların önceliğini de açıkça gösterir: sıcak hava yağmurdan önce gelir (sıcak günün öncesinde
     * sulanır), yağmur yalnızca dış mekân bitkisini etkiler.
     *
     * <pre>
     * Kural | Gecikmiş | Dış mekân | Önceki gün sıcak | O gün yağmurlu | Karar
     *   1   |  E       |   -       |   -              |   -            | OVERDUE (bugün sula)
     *   2   |  H       |   H       |   H              |   H            | NORMAL
     *   3   |  H       |   H       |   H              |   E            | NORMAL  (iç mekân yağmurdan etkilenmez)
     *   4   |  H       |   H       |   E              |   -            | HEAT    (bir gün erken)
     *   5   |  H       |   E       |   H              |   H            | NORMAL
     *   6   |  H       |   E       |   H              |   E            | RAIN    (bir gün ertele)
     *   7   |  H       |   E       |   E              |   -            | HEAT
     * </pre>
     */
    @ParameterizedTest(name = "kural {0}: gecikmiş={1}, dış mekân={2}, sıcak={3}, yağmurlu={4} → {5}")
    @CsvSource({
            "1, true,  false, false, false, OVERDUE, 0",
            "1, true,  true,  true,  true,  OVERDUE, 0",
            "2, false, false, false, false, NORMAL,  3",
            "3, false, false, false, true,  NORMAL,  3",
            "4, false, false, true,  false, HEAT,    2",
            "4, false, false, true,  true,  HEAT,    2",
            "5, false, true,  false, false, NORMAL,  3",
            "6, false, true,  false, true,  RAIN,    4",
            "7, false, true,  true,  false, HEAT,    2",
            "7, false, true,  true,  true,  HEAT,    2"
    })
    @DisplayName("Karar tablosu: gecikme, mekân, sıcaklık ve yağmurun her birleşimi doğru karara varır")
    void decisionTable(int rule, boolean overdue, boolean outdoor, boolean hotDayBefore, boolean rainyDay,
                       WateringPlan.Cause expected, int daysFromToday) {
        // Sulama aralığı 3 gün: gecikmemişse temel tarih bugün + 3, gecikmişse son sulama 5 gün önce
        LocalDate lastWatered = overdue ? TODAY.minusDays(5) : TODAY;
        LocalDate base = lastWatered.plusDays(3);
        List<DailyWeather> forecast = new ArrayList<>();
        forecast.add(weather(base.minusDays(1), hotDayBefore ? 35 : 20, 0));
        forecast.add(weather(base, 20, rainyDay ? 12 : 0));

        WateringPlan plan = scheduler.plan(plant(3, outdoor, lastWatered), forecast, TODAY);

        assertThat(plan.cause()).as("kural %d", rule).isEqualTo(expected);
        assertThat(plan.nextWatering()).as("kural %d", rule).isEqualTo(TODAY.plusDays(daysFromToday));
    }
}
