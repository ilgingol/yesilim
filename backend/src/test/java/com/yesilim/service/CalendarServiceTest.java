package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.service.CalendarService.CalendarEntry;
import com.yesilim.service.CalendarService.CalendarMonth;
import com.yesilim.service.CalendarService.EntryStatus;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CalendarServiceTest {

    /** İlkbahar (sulama aralığı değişmez). */
    private static final LocalDate TODAY = LocalDate.of(2026, 4, 15);
    private static final double ANKARA = 39.9;

    private static PlantWithPlan plant(int interval, LocalDate nextWatering, boolean overdue,
                                       Integer fertilizingInterval, LocalDate nextFertilizing) {
        Plant plant = new Plant("Fesleğen", null, interval, false, TODAY);
        plant.setId(1L);
        plant.setFertilizingIntervalDays(fertilizingInterval);
        FertilizingPlan fertilizing = nextFertilizing == null ? null : new FertilizingPlan(nextFertilizing, "Normal");
        return new PlantWithPlan(plant, new WateringPlan(nextWatering, "Normal", overdue), fertilizing);
    }

    private static List<LocalDate> dates(List<CalendarEntry> entries, CareType type) {
        return entries.stream().filter(e -> e.type() == type).map(CalendarEntry::date).toList();
    }

    @Test
    @DisplayName("Sulama ilk plandan başlayıp aralık kadar tekrarlanır; ay sonunu geçmez")
    void wateringRepeatsUntilEndOfRange() {
        List<CalendarEntry> entries = CalendarService.planned(plant(5, TODAY.plusDays(2), false, null, null),
                ANKARA, TODAY, TODAY.withDayOfMonth(1), TODAY.withDayOfMonth(30));

        assertThat(dates(entries, CareType.WATERED)).containsExactly(
                LocalDate.of(2026, 4, 17), LocalDate.of(2026, 4, 22), LocalDate.of(2026, 4, 27));
        assertThat(entries).allMatch(e -> e.status() == EntryStatus.PLANNED && e.plantName().equals("Fesleğen"));
    }

    @Test
    @DisplayName("Geciken sulama bugüne 'gecikti' olarak yazılır, sonrakiler normal planlanır")
    void overdueWateringIsMarkedOnToday() {
        List<CalendarEntry> entries = CalendarService.planned(plant(7, TODAY, true, null, null),
                ANKARA, TODAY, TODAY, TODAY.plusDays(14));

        assertThat(entries).extracting(CalendarEntry::date, CalendarEntry::status).containsExactly(
                tuple(TODAY, EntryStatus.OVERDUE),
                tuple(TODAY.plusDays(7), EntryStatus.PLANNED),
                tuple(TODAY.plusDays(14), EntryStatus.PLANNED));
    }

    @Test
    @DisplayName("Tekrarlarda her tarihin mevsimi kullanılır: yaz başlayınca aralık kısalır")
    void repetitionUsesSeasonOfEachDate() {
        LocalDate may30 = LocalDate.of(2026, 5, 30);
        List<CalendarEntry> entries = CalendarService.planned(plant(10, may30, false, null, null),
                ANKARA, may30, may30, LocalDate.of(2026, 6, 30));

        // 30 Mayıs ilkbahar: +10 → 9 Haziran; Haziran yaz: +8 → 17 Haziran, 25 Haziran
        assertThat(dates(entries, CareType.WATERED)).containsExactly(
                may30, LocalDate.of(2026, 6, 9), LocalDate.of(2026, 6, 17), LocalDate.of(2026, 6, 25));
    }

    @Test
    @DisplayName("Gübreleme kendi aralığıyla planlanır; aralık yoksa planlanmaz")
    void fertilizingIsPlannedWithItsOwnInterval() {
        List<CalendarEntry> withFertilizer = CalendarService.planned(
                plant(30, TODAY.plusDays(20), false, 14, TODAY.plusDays(1)),
                ANKARA, TODAY, TODAY, TODAY.plusDays(30));
        List<CalendarEntry> without = CalendarService.planned(plant(30, TODAY.plusDays(20), false, null, null),
                ANKARA, TODAY, TODAY, TODAY.plusDays(30));

        assertThat(dates(withFertilizer, CareType.FERTILIZED))
                .containsExactly(TODAY.plusDays(1), TODAY.plusDays(15), TODAY.plusDays(29));
        assertThat(dates(without, CareType.FERTILIZED)).isEmpty();
    }

    @Test
    @DisplayName("Aralığın başından önceki ve bugünden önceki tarihler yazılmaz")
    void datesBeforeRangeOrTodayAreSkipped() {
        List<CalendarEntry> entries = CalendarService.planned(plant(3, TODAY.plusDays(1), false, null, null),
                ANKARA, TODAY, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 7));

        assertThat(dates(entries, CareType.WATERED)).containsExactly(
                LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 7));
    }

    @Test
    @DisplayName("12 aydan uzak bir ay istenirse alan hatası verilir, veri okunmaz")
    void monthTooFarIsRejected() {
        CareEventRepository repository = mock(CareEventRepository.class);
        PlantService plantService = mock(PlantService.class);
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        CalendarService service = new CalendarService(plantService, repository, clock);

        assertThatThrownBy(() -> service.month(1L, YearMonth.of(2027, 5)))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessageContaining("12 ay");
        assertThatThrownBy(() -> service.month(1L, YearMonth.of(2025, 3))).isInstanceOf(InvalidFieldException.class);
        verifyNoInteractions(repository, plantService);
    }

    @Test
    @DisplayName("Bu ay: yapılanlar ve planlananlar birlikte, tarihe göre sıralı")
    void currentMonthCombinesDoneAndPlannedEntriesInDateOrder() {
        PlantWithPlan item = plant(10, TODAY.plusDays(5), false, null, null);
        CareEventRepository repository = mock(CareEventRepository.class);
        when(repository.findForOwnerBetween(1L, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)))
                .thenReturn(List.of(new CareEvent(item.plant(), CareType.WATERED, LocalDate.of(2026, 4, 10), Instant.EPOCH)));
        PlantService plantService = mock(PlantService.class);
        when(plantService.overview(1L)).thenReturn(new Overview(Location.DEFAULT, Season.SPRING, List.of(), List.of(item)));
        CalendarService service = new CalendarService(plantService, repository, fixedClock());

        CalendarMonth month = service.month(1L, YearMonth.of(2026, 4));

        assertThat(month.today()).isEqualTo(TODAY);
        assertThat(month.entries()).extracting(CalendarEntry::date, CalendarEntry::status).containsExactly(
                tuple(LocalDate.of(2026, 4, 10), EntryStatus.DONE),
                tuple(LocalDate.of(2026, 4, 20), EntryStatus.PLANNED),
                tuple(LocalDate.of(2026, 4, 30), EntryStatus.PLANNED));
    }

    @Test
    @DisplayName("Geçmiş ay yalnızca kayıtlardan, gelecek ay yalnızca plandan okunur")
    void pastMonthReadsOnlyHistoryAndFutureMonthOnlyThePlan() {
        CareEventRepository repository = mock(CareEventRepository.class);
        PlantService plantService = mock(PlantService.class);
        when(plantService.overview(1L)).thenReturn(new Overview(Location.DEFAULT, Season.SPRING, List.of(),
                List.of(plant(10, TODAY.plusDays(5), false, null, null))));
        CalendarService service = new CalendarService(plantService, repository, fixedClock());

        assertThat(service.month(1L, YearMonth.of(2026, 3)).entries()).isEmpty();
        verify(plantService, never()).overview(anyLong());

        assertThat(service.month(1L, YearMonth.of(2026, 5)).entries()).isNotEmpty();
        verify(repository, never()).findForOwnerBetween(anyLong(), eq(LocalDate.of(2026, 5, 1)),
                any());
    }

    private static Clock fixedClock() {
        return Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
    }
}
