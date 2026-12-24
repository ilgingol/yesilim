package com.yesilim.service;

import com.yesilim.model.CareType;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import com.yesilim.service.TodayService.CareTask;
import com.yesilim.service.TodayService.TodaySummary;
import com.yesilim.weather.WeatherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TodayServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private static final long OWNER_ID = 7L;

    @Mock
    private PlantService plantService;
    @Mock
    private WeatherService weatherService;

    private TodayService service;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new TodayService(plantService, new WeatherAlertService(), weatherService, fixed);
    }

    private static PlantWithPlan item(long id, String name, LocalDate lastWatered, int interval, LocalDate nextWatering,
                                      FertilizingPlan fertilizing) {
        Plant plant = new Plant(name, null, interval, false, lastWatered);
        plant.setId(id);
        boolean overdue = lastWatered.plusDays(interval).isBefore(TODAY);
        return new PlantWithPlan(plant, new WateringPlan(nextWatering, "Normal sulama takvimi", overdue), fertilizing);
    }

    private void givenOverview(List<DailyWeather> forecast, PlantWithPlan... plants) {
        when(plantService.overview(OWNER_ID))
                .thenReturn(new Overview(Location.DEFAULT, Season.SUMMER, forecast, List.of(plants)));
    }

    @Test
    void groupsTasksIntoTodayAndUpcoming() {
        givenOverview(List.of(),
                item(1, "Fesleğen", TODAY.minusDays(2), 2, TODAY, null),
                item(2, "Aloe", TODAY.minusDays(7), 10, TODAY.plusDays(3), null),
                item(3, "Kaktüs", TODAY, 30, TODAY.plusDays(30), null));

        TodaySummary summary = service.summary(OWNER_ID);

        assertThat(summary.tasks()).extracting(CareTask::plantName).containsExactly("Fesleğen");
        assertThat(summary.upcoming()).extracting(CareTask::plantName).containsExactly("Aloe");
        assertThat(summary.plantCount()).isEqualTo(3);
        assertThat(summary.date()).isEqualTo(TODAY);
    }

    @Test
    void overdueTasksAreMarkedAndListedFirst() {
        givenOverview(List.of(),
                item(1, "Aloe", TODAY.minusDays(2), 2, TODAY, null),
                item(2, "Begonya", TODAY.minusDays(9), 3, TODAY, null));

        List<CareTask> tasks = service.summary(OWNER_ID).tasks();

        assertThat(tasks).extracting(CareTask::plantName).containsExactly("Begonya", "Aloe");
        assertThat(tasks.get(0).overdue()).isTrue();
        assertThat(tasks.get(1).overdue()).isFalse();
    }

    @Test
    void fertilizingIsAddedAsSeparateTask() {
        PlantWithPlan withFertilizing = item(1, "Domates", TODAY.minusDays(1), 2, TODAY.plusDays(1),
                new FertilizingPlan(TODAY, "Henüz gübrelenmedi, bugün gübreleyebilirsiniz"));
        givenOverview(List.of(), withFertilizing);

        TodaySummary summary = service.summary(OWNER_ID);

        assertThat(summary.tasks()).singleElement().satisfies(task -> {
            assertThat(task.type()).isEqualTo(CareType.FERTILIZED);
            assertThat(task.overdue()).isFalse(); // hiç gübrelenmemiş bitki "gecikmiş" sayılmaz
        });
        assertThat(summary.upcoming()).extracting(CareTask::type).containsExactly(CareType.WATERED);
    }

    @Test
    void todaysWeatherIsPickedFromForecast() {
        DailyWeather today = new DailyWeather(TODAY, 24.5, 0.0);
        givenOverview(List.of(today, new DailyWeather(TODAY.plusDays(1), 31, 6)));

        TodaySummary summary = service.summary(OWNER_ID);

        assertThat(summary.weather()).isEqualTo(today);
        assertThat(summary.forecast()).hasSize(2);
        assertThat(summary.tasks()).isEmpty();
    }

    @Test
    void weatherIsNullWhenForecastHasNoEntryForToday() {
        givenOverview(List.of(new DailyWeather(TODAY.plusDays(1), 20, 0)));

        assertThat(service.summary(OWNER_ID).weather()).isNull();
    }

    @Test
    void weatherAlertsAndSeasonAreIncluded() {
        Plant tomato = new Plant("Domates", null, 2, true, TODAY);
        tomato.setId(9L);
        PlantWithPlan outdoor = new PlantWithPlan(tomato, new WateringPlan(TODAY.plusDays(2), "Normal sulama takvimi"), null);
        givenOverview(List.of(new DailyWeather(TODAY.plusDays(1), 4, -2.0, 0, 10.0)), outdoor);

        TodaySummary summary = service.summary(OWNER_ID);

        assertThat(summary.season()).isEqualTo(Season.SUMMER);
        assertThat(summary.alerts()).singleElement().satisfies(alert -> {
            assertThat(alert.type()).isEqualTo(WeatherAlertService.AlertType.FROST);
            assertThat(alert.plantNames()).containsExactly("Domates");
        });
    }

    @Test
    void currentWeatherIsIncludedWhenAvailable() {
        givenOverview(List.of());
        CurrentWeather now = new CurrentWeather(-0.4, -3.3, 4.6, "Open-Meteo");
        when(weatherService.getCurrent(Location.DEFAULT)).thenReturn(Optional.of(now));

        assertThat(service.summary(OWNER_ID).current()).isEqualTo(now);
    }

    @Test
    void missingCurrentWeatherIsNull() {
        givenOverview(List.of());
        when(weatherService.getCurrent(Location.DEFAULT)).thenReturn(Optional.empty());

        assertThat(service.summary(OWNER_ID).current()).isNull();
    }

    @Test
    void plantsNeedingAttentionAreListedSickFirst() {
        PlantWithPlan basil = item(1, "Fesleğen", TODAY, 3, TODAY.plusDays(3), null);
        PlantWithPlan aloe = item(2, "Aloe", TODAY, 10, TODAY.plusDays(10), null);
        PlantWithPlan cactus = item(3, "Kaktüs", TODAY, 30, TODAY.plusDays(30), null);
        basil.plant().setHealth(HealthStatus.NEEDS_ATTENTION);
        cactus.plant().setHealth(HealthStatus.SICK);
        givenOverview(List.of(), basil, aloe, cactus);

        assertThat(service.summary(OWNER_ID).needsAttention())
                .extracting(TodayService.PlantAttention::plantName)
                .containsExactly("Kaktüs", "Fesleğen");
    }
}
