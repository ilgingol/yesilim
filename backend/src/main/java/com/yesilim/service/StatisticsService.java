package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantNoteRepository;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bakım istatistikleri: seçilen dönemdeki bakım sayıları, zamanında sulama oranı, dönemin etkinlik grafiği,
 * sağlık dağılımı ve bitki bazında özet.
 *
 * <p><b>Etkinlik grafiği</b> seçilen dönemi kapsar ve sütun sayısı okunabilir kalsın diye birimi döneme göre
 * seçilir: 31 güne kadar günlük, 120 güne kadar haftalık (pazartesi–pazar), daha uzunsa aylık. Dönemin başına ve
 * sonuna denk gelen yarım hafta/ay, yalnızca dönem içindeki günleriyle sayılır; böylece sütunların toplamı her zaman
 * özet sayılarına eşittir.</p>
 *
 * <p><b>Zamanında sulama:</b> Bir sulama, aynı bitkinin bir önceki sulamasından en fazla
 * "mevsime göre düzeltilmiş aralık + 1 gün" sonra yapıldıysa zamanındadır. Bir günlük tolerans, yağmur nedeniyle
 * ertelenen sulamaların gecikme sayılmaması içindir. Önceki sulaması bilinmeyen kayıt orana katılmaz.</p>
 */
@Service
@Transactional(readOnly = true)
public class StatisticsService {

    static final int MIN_DAYS = 7;
    static final int MAX_DAYS = 365;
    static final int DAILY_UP_TO_DAYS = 31;
    static final int WEEKLY_UP_TO_DAYS = 120;
    static final int ON_TIME_TOLERANCE_DAYS = 1;

    /** Etkinlik grafiğindeki bir sütunun kapsadığı süre. */
    public enum ActivityUnit { DAY, WEEK, MONTH }

    /** Grafikte bir sütun: {@code start}–{@code end} (ikisi de dahil) arasındaki bakım sayıları. */
    public record ActivityBucket(LocalDate start, LocalDate end, int watered, int fertilized) {
    }

    public record PlantStats(Long plantId, String plantName, int watered, int fertilized, Integer onTimePercent,
                             HealthStatus health) {
    }

    public record Statistics(int periodDays, LocalDate from, LocalDate to, int plantCount, int wateredCount,
                             int fertilizedCount, long noteCount, Integer onTimePercent, int overdueNow,
                             Map<HealthStatus, Long> health, ActivityUnit activityUnit, List<ActivityBucket> activity,
                             List<PlantStats> plants) {
    }

    private final PlantService plantService;
    private final CareEventRepository careEventRepository;
    private final PlantNoteRepository noteRepository;
    private final Clock clock;

    public StatisticsService(PlantService plantService, CareEventRepository careEventRepository,
                             PlantNoteRepository noteRepository, Clock clock) {
        this.plantService = plantService;
        this.careEventRepository = careEventRepository;
        this.noteRepository = noteRepository;
        this.clock = clock;
    }

    public Statistics statistics(long ownerId, int days) {
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new InvalidFieldException("days", "Dönem " + MIN_DAYS + " ile " + MAX_DAYS + " gün arasında olmalı");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minusDays(days - 1L);
        // Dönemin ilk sulamasının "zamanında" olup olmadığını anlamak için önceki kayıtlar da gerekir.
        List<CareEvent> events = careEventRepository.findForOwnerBetween(ownerId, from.minusDays(90), today);

        Overview overview = plantService.overview(ownerId);
        double latitude = overview.location().latitude();
        List<Plant> plants = overview.plants().stream().map(PlantWithPlan::plant).toList();

        Map<Long, List<CareEvent>> byPlant = events.stream()
                .collect(Collectors.groupingBy(e -> e.getPlant().getId(), LinkedHashMap::new, Collectors.toList()));
        int onTime = 0;
        int judged = 0;
        List<PlantStats> plantStats = new ArrayList<>();
        for (Plant plant : plants) {
            List<CareEvent> own = byPlant.getOrDefault(plant.getId(), List.of());
            int[] punctuality = punctuality(own, plant.getWateringIntervalDays(), latitude, from);
            onTime += punctuality[0];
            judged += punctuality[1];
            plantStats.add(new PlantStats(plant.getId(), plant.getName(),
                    count(own, CareType.WATERED, from, today), count(own, CareType.FERTILIZED, from, today),
                    percent(punctuality[0], punctuality[1]), plant.getHealth()));
        }

        Map<HealthStatus, Long> health = new EnumMap<>(HealthStatus.class);
        for (HealthStatus status : HealthStatus.values()) {
            health.put(status, plants.stream().filter(p -> p.getHealth() == status).count());
        }
        int overdueNow = (int) overview.plants().stream().filter(p -> p.plan().overdue()).count();
        long notes = noteRepository.countByPlantOwnerIdAndCreatedAtGreaterThanEqual(ownerId,
                from.atStartOfDay(clock.getZone()).toInstant());

        return new Statistics(days, from, today, plants.size(),
                count(events, CareType.WATERED, from, today), count(events, CareType.FERTILIZED, from, today),
                notes, percent(onTime, judged), overdueNow, health, unitFor(days), activity(events, from, today, unitFor(days)),
                plantStats);
    }

    /**
     * Bir bitkinin dönem içindeki sulamalarından kaçının zamanında olduğu.
     *
     * @return [zamanında, değerlendirilen]
     */
    static int[] punctuality(List<CareEvent> events, int intervalDays, double latitude, LocalDate from) {
        List<LocalDate> waterings = events.stream()
                .filter(e -> e.getType() == CareType.WATERED)
                .map(CareEvent::getOccurredOn)
                .sorted()
                .toList();
        int onTime = 0;
        int judged = 0;
        for (int i = 1; i < waterings.size(); i++) {
            LocalDate previous = waterings.get(i - 1);
            LocalDate current = waterings.get(i);
            if (current.isBefore(from)) {
                continue;
            }
            long gap = ChronoUnit.DAYS.between(previous, current);
            int allowed = Season.of(previous, latitude).adjust(intervalDays) + ON_TIME_TOLERANCE_DAYS;
            judged++;
            if (gap <= allowed) {
                onTime++;
            }
        }
        return new int[]{onTime, judged};
    }

    /** Dönem uzunluğuna göre grafik birimi: 7 ve 30 gün günlük, 90 gün haftalık, 365 gün aylık sütun verir. */
    static ActivityUnit unitFor(int days) {
        if (days <= DAILY_UP_TO_DAYS) {
            return ActivityUnit.DAY;
        }
        return days <= WEEKLY_UP_TO_DAYS ? ActivityUnit.WEEK : ActivityUnit.MONTH;
    }

    /**
     * {@code from}–{@code to} aralığını birime göre ardışık sütunlara böler; boş sütunlar da listelenir.
     * Haftalar pazar, aylar ay sonunda biter; ilk ve son sütun aralığın dışına taşmaz.
     */
    static List<ActivityBucket> activity(List<CareEvent> events, LocalDate from, LocalDate to, ActivityUnit unit) {
        List<ActivityBucket> buckets = new ArrayList<>();
        LocalDate start = from;
        while (!start.isAfter(to)) {
            LocalDate end = switch (unit) {
                case DAY -> start;
                case WEEK -> start.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
                case MONTH -> start.with(TemporalAdjusters.lastDayOfMonth());
            };
            if (end.isAfter(to)) {
                end = to;
            }
            buckets.add(new ActivityBucket(start, end, count(events, CareType.WATERED, start, end),
                    count(events, CareType.FERTILIZED, start, end)));
            start = end.plusDays(1);
        }
        return buckets;
    }

    private static int count(List<CareEvent> events, CareType type, LocalDate from, LocalDate to) {
        return (int) events.stream()
                .filter(e -> e.getType() == type && !e.getOccurredOn().isBefore(from) && !e.getOccurredOn().isAfter(to))
                .count();
    }

    /** Yüzde, tam sayıya yuvarlanmış; değerlendirilecek kayıt yoksa {@code null}. */
    static Integer percent(int part, int total) {
        return total == 0 ? null : (int) Math.round(100.0 * part / total);
    }
}
