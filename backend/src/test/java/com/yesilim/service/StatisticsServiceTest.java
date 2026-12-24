package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantNoteRepository;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import com.yesilim.service.StatisticsService.ActivityBucket;
import com.yesilim.service.StatisticsService.ActivityUnit;
import com.yesilim.service.StatisticsService.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StatisticsServiceTest {

    private static final double ANKARA = 39.9;
    private static final Plant PLANT = new Plant("Fesleğen", null, 4, false, LocalDate.of(2026, 4, 1));

    private static CareEvent event(CareType type, String date) {
        return new CareEvent(PLANT, type, LocalDate.parse(date), Instant.EPOCH);
    }

    @Test
    @DisplayName("Aralık + 1 gün içinde yapılan sulama zamanındadır, daha geç olan değildir")
    void wateringWithinIntervalPlusToleranceIsOnTime() {
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2026-04-01"),
                event(CareType.WATERED, "2026-04-05"),   // 4 gün: zamanında
                event(CareType.WATERED, "2026-04-10"),   // 5 gün: 1 gün tolerans içinde
                event(CareType.WATERED, "2026-04-16"),   // 6 gün: gecikmiş
                event(CareType.FERTILIZED, "2026-04-16"));

        assertThat(StatisticsService.punctuality(events, 4, ANKARA, LocalDate.of(2026, 4, 1))).containsExactly(2, 3);
    }

    @Test
    @DisplayName("Dönemden önceki sulama yalnızca karşılaştırma için kullanılır; kışın aralık uzar")
    void earlierWateringOnlyServesAsReference() {
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2026-01-01"),
                event(CareType.WATERED, "2026-01-07"),   // kış: 4 × 1,5 = 6 gün → zamanında
                event(CareType.WATERED, "2026-01-15"));  // 8 gün > 6 + 1 → gecikmiş

        assertThat(StatisticsService.punctuality(events, 4, ANKARA, LocalDate.of(2026, 1, 5))).containsExactly(1, 2);
        assertThat(StatisticsService.punctuality(events, 4, ANKARA, LocalDate.of(2026, 1, 10))).containsExactly(0, 1);
    }

    @Test
    void percentIsRoundedAndEmptyWhenNothingToJudge() {
        assertThat(StatisticsService.percent(2, 3)).isEqualTo(67);
        assertThat(StatisticsService.percent(0, 0)).isNull();
    }

    @Test
    @DisplayName("Grafik birimi döneme göre seçilir: 1 hafta ve 1 ay günlük, 3 ay haftalık, 1 yıl aylık")
    void chartUnitFollowsThePeriod() {
        assertThat(StatisticsService.unitFor(7)).isEqualTo(ActivityUnit.DAY);
        assertThat(StatisticsService.unitFor(31)).isEqualTo(ActivityUnit.DAY);
        assertThat(StatisticsService.unitFor(90)).isEqualTo(ActivityUnit.WEEK);
        assertThat(StatisticsService.unitFor(120)).isEqualTo(ActivityUnit.WEEK);
        assertThat(StatisticsService.unitFor(365)).isEqualTo(ActivityUnit.MONTH);
    }

    @Test
    @DisplayName("Günlük grafik dönemin her gününe bir sütun verir; boş günler sıfırdır")
    void dailyActivityHasOneBucketPerDay() {
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2026-04-08"),   // dönemden önce: sayılmaz
                event(CareType.WATERED, "2026-04-09"),
                event(CareType.FERTILIZED, "2026-04-09"),
                event(CareType.WATERED, "2026-04-15"));

        List<ActivityBucket> days = StatisticsService.activity(events,
                LocalDate.of(2026, 4, 9), LocalDate.of(2026, 4, 15), ActivityUnit.DAY);

        assertThat(days).hasSize(7);
        assertThat(days.get(0)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 4, 9), LocalDate.of(2026, 4, 9), 1, 1));
        assertThat(days.get(3).watered() + days.get(3).fertilized()).isZero();
        assertThat(days.get(6)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 4, 15), LocalDate.of(2026, 4, 15), 1, 0));
    }

    @Test
    @DisplayName("Haftalık sütunlar pazartesi–pazardır; dönemin başındaki ve sonundaki yarım hafta kırpılır")
    void weeklyBucketsAreClippedToThePeriod() {
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2026-01-16"),   // ilk (kırpılmış) hafta: Cuma
                event(CareType.WATERED, "2026-01-19"),   // ikinci haftanın pazartesisi
                event(CareType.WATERED, "2026-01-25"),   // aynı haftanın pazarı
                event(CareType.FERTILIZED, "2026-04-15"));

        // 16 Ocak 2026 Cuma, 15 Nisan 2026 Çarşamba: 90 gün
        List<ActivityBucket> weeks = StatisticsService.activity(events,
                LocalDate.of(2026, 1, 16), LocalDate.of(2026, 4, 15), ActivityUnit.WEEK);

        assertThat(weeks).hasSize(14);
        assertThat(weeks.get(0)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 1, 16), LocalDate.of(2026, 1, 18), 1, 0));
        assertThat(weeks.get(1)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 1, 19), LocalDate.of(2026, 1, 25), 2, 0));
        assertThat(weeks.get(13)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 4, 13), LocalDate.of(2026, 4, 15), 0, 1));
        assertThat(weeks.stream().mapToInt(ActivityBucket::watered).sum()).isEqualTo(3);
    }

    @Test
    @DisplayName("Aylık sütunlar takvim aylarıdır; bir yıllık dönem kırpılmış ilk ve son ayla 13 sütun verir")
    void monthlyBucketsFollowCalendarMonths() {
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2025-04-15"),
                event(CareType.WATERED, "2026-02-28"),
                event(CareType.WATERED, "2026-04-15"));

        List<ActivityBucket> months = StatisticsService.activity(events,
                LocalDate.of(2025, 4, 16), LocalDate.of(2026, 4, 15), ActivityUnit.MONTH);

        assertThat(months).hasSize(13);
        assertThat(months.get(0)).isEqualTo(new ActivityBucket(LocalDate.of(2025, 4, 16), LocalDate.of(2025, 4, 30), 0, 0));
        assertThat(months.get(10)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28), 1, 0));
        assertThat(months.get(12)).isEqualTo(new ActivityBucket(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 15), 1, 0));
    }

    @ParameterizedTest
    @ValueSource(ints = {6, 366})
    void periodMustBeBetweenOneWeekAndOneYear(int days) {
        StatisticsService service = new StatisticsService(mock(PlantService.class), mock(CareEventRepository.class),
                mock(PlantNoteRepository.class), Clock.systemUTC());

        assertThatThrownBy(() -> service.statistics(1L, days))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Dönem 7 ile 365 gün arasında olmalı");
    }

    @Test
    @DisplayName("Özet: dönem içi sayılar, zamanında sulama oranı, geciken bitki ve sağlık dağılımı")
    void statisticsSummarisesThePeriodPerPlantAndOverall() {
        LocalDate today = LocalDate.of(2026, 4, 15);
        Plant basil = new Plant("Fesleğen", null, 4, false, today.minusDays(4));
        basil.setId(1L);
        Plant fern = new Plant("Eğrelti", null, 3, false, today.minusDays(10));
        fern.setId(2L);
        fern.setHealth(HealthStatus.SICK);

        PlantService plants = mock(PlantService.class);
        when(plants.overview(1L)).thenReturn(new Overview(Location.DEFAULT, Season.SPRING, List.of(), List.of(
                new PlantWithPlan(basil, new WateringPlan(today, "Normal", false, WateringPlan.Cause.NORMAL),
                        new FertilizingPlan(null, "Takip edilmiyor")),
                new PlantWithPlan(fern, new WateringPlan(today.minusDays(7), "Gecikti", true, WateringPlan.Cause.OVERDUE),
                        new FertilizingPlan(null, "Takip edilmiyor")))));
        CareEventRepository events = mock(CareEventRepository.class);
        when(events.findForOwnerBetween(anyLong(), any(), any())).thenReturn(List.of(
                new CareEvent(basil, CareType.WATERED, LocalDate.of(2026, 4, 3), Instant.EPOCH),
                new CareEvent(basil, CareType.WATERED, LocalDate.of(2026, 4, 7), Instant.EPOCH),
                new CareEvent(basil, CareType.WATERED, LocalDate.of(2026, 4, 11), Instant.EPOCH),
                new CareEvent(basil, CareType.FERTILIZED, LocalDate.of(2026, 4, 11), Instant.EPOCH),
                new CareEvent(fern, CareType.WATERED, LocalDate.of(2026, 3, 20), Instant.EPOCH)));
        PlantNoteRepository notes = mock(PlantNoteRepository.class);
        when(notes.countByPlantOwnerIdAndCreatedAtGreaterThanEqual(anyLong(), any())).thenReturn(2L);
        StatisticsService service = new StatisticsService(plants, events, notes,
                Clock.fixed(Instant.parse("2026-04-15T09:00:00Z"), ZoneOffset.UTC));

        Statistics stats = service.statistics(1L, 7);

        assertThat(stats.from()).isEqualTo(LocalDate.of(2026, 4, 9));
        assertThat(stats.to()).isEqualTo(today);
        assertThat(stats.plantCount()).isEqualTo(2);
        assertThat(stats.wateredCount()).as("yalnızca dönem içindeki sulama").isEqualTo(1);
        assertThat(stats.fertilizedCount()).isEqualTo(1);
        assertThat(stats.noteCount()).isEqualTo(2);
        assertThat(stats.onTimePercent()).as("11 Nisan, 7 Nisan'dan 4 gün sonra: zamanında").isEqualTo(100);
        assertThat(stats.overdueNow()).isEqualTo(1);
        assertThat(stats.health()).contains(entry(HealthStatus.HEALTHY, 1L), entry(HealthStatus.SICK, 1L));
        assertThat(stats.activityUnit()).isEqualTo(ActivityUnit.DAY);
        assertThat(stats.activity()).hasSize(7);
        assertThat(stats.plants()).extracting(StatisticsService.PlantStats::plantName).containsExactly("Fesleğen", "Eğrelti");
        assertThat(stats.plants().get(1).watered()).isZero();
        assertThat(stats.plants().get(1).onTimePercent()).as("dönemde sulanmadı: değerlendirilemez").isNull();
    }
}
