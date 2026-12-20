package com.yesilim.service;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.Plant;
import com.yesilim.service.StatisticsService.WeeklyActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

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
    @DisplayName("Haftalık etkinlik pazartesiden başlayan 12 hafta döner; boş haftalar sıfırdır")
    void weeklyActivityCoversTwelveWeeks() {
        LocalDate firstMonday = LocalDate.of(2026, 1, 26);
        List<CareEvent> events = List.of(
                event(CareType.WATERED, "2026-01-26"),
                event(CareType.WATERED, "2026-02-01"),   // aynı haftanın pazarı
                event(CareType.FERTILIZED, "2026-02-02"),
                event(CareType.WATERED, "2026-04-19"));  // 12. hafta

        List<WeeklyActivity> weeks = StatisticsService.weekly(events, firstMonday);

        assertThat(weeks).hasSize(12);
        assertThat(weeks.get(0)).isEqualTo(new WeeklyActivity(firstMonday, 2, 0));
        assertThat(weeks.get(1)).isEqualTo(new WeeklyActivity(LocalDate.of(2026, 2, 2), 0, 1));
        assertThat(weeks.get(5).watered() + weeks.get(5).fertilized()).isZero();
        assertThat(weeks.get(11)).isEqualTo(new WeeklyActivity(LocalDate.of(2026, 4, 13), 1, 0));
    }
}
