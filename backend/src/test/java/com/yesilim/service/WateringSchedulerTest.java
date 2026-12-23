package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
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
}
