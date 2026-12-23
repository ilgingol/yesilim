package com.yesilim.service;

import com.yesilim.model.CareType;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import com.yesilim.model.CurrentWeather;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import com.yesilim.service.WeatherAlertService.WeatherAlert;
import com.yesilim.weather.WeatherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * "Bugün" paneli: bugün yapılması gereken bakım işleri, önümüzdeki günlerde yaklaşanlar ve günün havası.
 * Bakım tarihleri {@link WateringScheduler} ve {@link FertilizingScheduler} tarafından hesaplanır;
 * bu sınıf yalnızca sonuçları güne göre gruplar.
 */
@Service
public class TodayService {

    /** "Yaklaşanlar" listesinin kaç gün ileriye baktığı. */
    static final int UPCOMING_DAYS = 3;

    private final PlantService plantService;
    private final WeatherAlertService alertService;
    private final WeatherService weatherService;
    private final Clock clock;

    public TodayService(PlantService plantService, WeatherAlertService alertService, WeatherService weatherService,
                        Clock clock) {
        this.plantService = plantService;
        this.alertService = alertService;
        this.weatherService = weatherService;
        this.clock = clock;
    }

    /** Tek bir bakım işi. {@code overdue}: planlanan tarih geçmiş ve bugüne alınmış. */
    public record CareTask(long plantId, String plantName, CareType type, LocalDate dueDate, String reason, boolean overdue) {
    }

    /**
     * @param current anlık hava; alınamazsa {@code null}
     * @param weather bugünün günlük tahmini (en yüksek/en düşük, yağış); yoksa {@code null}
     */
    public record TodaySummary(LocalDate date, Location location, Season season, CurrentWeather current,
                               DailyWeather weather,
                               List<DailyWeather> forecast, List<WeatherAlert> alerts,
                               List<CareTask> tasks, List<CareTask> upcoming, List<PlantAttention> needsAttention,
                               int plantCount) {
    }

    /** Sağlık durumu "ilgi istiyor" veya "hasta" olarak işaretlenmiş bitki. */
    public record PlantAttention(Long plantId, String plantName, HealthStatus health) {
    }

    @Transactional(readOnly = true)
    public TodaySummary summary(long ownerId) {
        LocalDate today = LocalDate.now(clock);
        Overview overview = plantService.overview(ownerId);

        List<CareTask> tasks = new ArrayList<>();
        List<CareTask> upcoming = new ArrayList<>();
        for (PlantWithPlan item : overview.plants()) {
            Plant plant = item.plant();
            add(new CareTask(plant.getId(), plant.getName(), CareType.WATERED, item.plan().nextWatering(),
                    item.plan().reason(), item.plan().overdue()),
                    today, tasks, upcoming);
            if (item.fertilizing() != null) {
                add(new CareTask(plant.getId(), plant.getName(), CareType.FERTILIZED, item.fertilizing().nextFertilizing(),
                        item.fertilizing().reason(),
                        isOverdue(plant.getLastFertilized(), plant.getFertilizingIntervalDays(), today)),
                        today, tasks, upcoming);
            }
        }
        Comparator<CareTask> order = Comparator.comparing(CareTask::dueDate)
                .thenComparing(CareTask::overdue, Comparator.reverseOrder())
                .thenComparing(CareTask::plantName);
        tasks.sort(order);
        upcoming.sort(order);

        DailyWeather weather = overview.forecast().stream().filter(d -> d.date().equals(today)).findFirst().orElse(null);
        List<Plant> plants = overview.plants().stream().map(PlantWithPlan::plant).toList();
        List<WeatherAlert> alerts = alertService.alerts(plants, overview.forecast(), today);
        CurrentWeather current = weatherService.getCurrent(overview.location()).orElse(null);
        // Önce hasta, sonra ilgi isteyen bitkiler
        List<PlantAttention> needsAttention = plants.stream()
                .filter(p -> p.getHealth() != HealthStatus.HEALTHY)
                .map(p -> new PlantAttention(p.getId(), p.getName(), p.getHealth()))
                .sorted(Comparator.comparing(PlantAttention::health, Comparator.reverseOrder())
                        .thenComparing(PlantAttention::plantName))
                .toList();
        return new TodaySummary(today, overview.location(), overview.season(), current, weather, overview.forecast(), alerts,
                tasks, upcoming, needsAttention, plants.size());
    }

    private static void add(CareTask task, LocalDate today, List<CareTask> tasks, List<CareTask> upcoming) {
        if (!task.dueDate().isAfter(today)) {
            tasks.add(task);
        } else if (!task.dueDate().isAfter(today.plusDays(UPCOMING_DAYS))) {
            upcoming.add(task);
        }
    }

    /** Son işlem + aralık bugünden önceyse iş gecikmiştir. Hiç yapılmamış işlem gecikmiş sayılmaz. */
    private static boolean isOverdue(LocalDate last, Integer interval, LocalDate today) {
        return last != null && interval != null && last.plusDays(interval).isBefore(today);
    }
}
