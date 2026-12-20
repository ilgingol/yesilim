package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.Plant;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class FertilizingSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private final FertilizingScheduler scheduler = new FertilizingScheduler();

    private Plant plant(boolean outdoor, Integer interval, LocalDate lastFertilized) {
        Plant plant = new Plant("Domates", null, 2, outdoor, TODAY);
        plant.setFertilizingIntervalDays(interval);
        plant.setLastFertilized(lastFertilized);
        return plant;
    }

    private static DailyWeather rainy(LocalDate date) {
        return new DailyWeather(date, 20, 12);
    }

    private static DailyWeather hot(LocalDate date) {
        return new DailyWeather(date, 34, 0);
    }

    @Test
    void noIntervalMeansNoPlan() {
        assertThat(scheduler.plan(plant(false, null, TODAY), List.of(), TODAY)).isEmpty();
    }

    @Test
    void normalScheduleAddsIntervalToLastFertilized() {
        FertilizingPlan plan = scheduler.plan(plant(false, 30, TODAY.minusDays(10)), List.of(), TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(TODAY.plusDays(20));
        assertThat(plan.reason()).isEqualTo("Normal gübreleme takvimi");
    }

    @Test
    void overdueFertilizingIsDueToday() {
        FertilizingPlan plan = scheduler.plan(plant(false, 14, TODAY.minusDays(20)), List.of(), TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(TODAY);
        assertThat(plan.reason()).contains("gecikti");
    }

    @Test
    void neverFertilizedPlantCanBeFertilizedToday() {
        FertilizingPlan plan = scheduler.plan(plant(false, 30, null), List.of(), TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(TODAY);
        assertThat(plan.reason()).contains("Henüz gübrelenmedi");
    }

    @Test
    void rainPostponesOutdoorFertilizing() {
        LocalDate due = TODAY.plusDays(2);
        List<DailyWeather> forecast = List.of(rainy(due), rainy(due.plusDays(1)));

        FertilizingPlan plan = scheduler.plan(plant(true, 30, due.minusDays(30)), forecast, TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(due.plusDays(2));
        assertThat(plan.reason()).contains("Yağmur").contains("2 gün");
    }

    @Test
    void heatPostponesOutdoorFertilizing() {
        LocalDate due = TODAY.plusDays(1);

        FertilizingPlan plan = scheduler.plan(plant(true, 30, due.minusDays(30)), List.of(hot(due)), TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(due.plusDays(1));
        assertThat(plan.reason()).contains("sıcak");
    }

    @Test
    void indoorPlantIgnoresWeather() {
        LocalDate due = TODAY.plusDays(1);

        FertilizingPlan plan = scheduler.plan(plant(false, 30, due.minusDays(30)), List.of(rainy(due), hot(due)), TODAY)
                .orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(due);
    }

    @Test
    void postponementIsCapped() {
        List<DailyWeather> twoRainyWeeks = IntStream.range(0, 14).mapToObj(i -> rainy(TODAY.plusDays(i))).toList();

        FertilizingPlan plan = scheduler.plan(plant(true, 30, TODAY.minusDays(30)), twoRainyWeeks, TODAY).orElseThrow();

        assertThat(plan.nextFertilizing()).isEqualTo(TODAY.plusDays(FertilizingScheduler.MAX_POSTPONE_DAYS));
    }
}
