package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.service.PlantService.Overview;
import com.yesilim.service.PlantService.PlantWithPlan;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Bakım takvimi: bir aydaki yapılmış bakımlar ve bugünden sonrası için planlanan bakımlar.
 * <ul>
 *   <li>Geçmiş: bakım geçmişindeki kayıtlar ({@link EntryStatus#DONE}).</li>
 *   <li>Gelecek: ilk tarih hava ve mevsim kurallarıyla hesaplanan plandır; sonrası, aralık kadar ileri tekrar edilir
 *       (sulamada her adımda o tarihin mevsimine göre düzeltilmiş aralık). Hava tahmini birkaç gün öteye
 *       uzanmadığından sonraki tekrarlar yalnızca takvime göredir.</li>
 *   <li>Geciken bakım bugüne {@link EntryStatus#OVERDUE} olarak yazılır.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class CalendarService {

    /** Takvimde gidilebilecek en uzak ay (geçmişe ve geleceğe). */
    static final int MAX_MONTHS_AWAY = 12;

    public enum EntryStatus { DONE, PLANNED, OVERDUE }

    public record CalendarEntry(LocalDate date, Long plantId, String plantName, CareType type, EntryStatus status) {
    }

    public record CalendarMonth(YearMonth month, LocalDate today, List<CalendarEntry> entries) {
    }

    private final PlantService plantService;
    private final CareEventRepository careEventRepository;
    private final Clock clock;

    public CalendarService(PlantService plantService, CareEventRepository careEventRepository, Clock clock) {
        this.plantService = plantService;
        this.careEventRepository = careEventRepository;
        this.clock = clock;
    }

    public CalendarMonth month(long ownerId, YearMonth month) {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        if (month.isBefore(current.minusMonths(MAX_MONTHS_AWAY)) || month.isAfter(current.plusMonths(MAX_MONTHS_AWAY))) {
            throw new InvalidFieldException("month", "Takvim en fazla " + MAX_MONTHS_AWAY + " ay öncesini ve sonrasını gösterir");
        }
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();

        List<CalendarEntry> entries = new ArrayList<>();
        if (!first.isAfter(today)) {
            for (CareEvent event : careEventRepository.findForOwnerBetween(ownerId, first, last)) {
                Plant plant = event.getPlant();
                entries.add(new CalendarEntry(event.getOccurredOn(), plant.getId(), plant.getName(), event.getType(),
                        EntryStatus.DONE));
            }
        }
        if (!last.isBefore(today)) {
            Overview overview = plantService.overview(ownerId);
            for (PlantWithPlan item : overview.plants()) {
                entries.addAll(planned(item, overview.location().latitude(), today, first, last));
            }
        }
        entries.sort(Comparator.comparing(CalendarEntry::date)
                .thenComparing(CalendarEntry::type)
                .thenComparing(CalendarEntry::plantName));
        return new CalendarMonth(month, today, entries);
    }

    /** Bir bitkinin [from, to] aralığındaki planlanmış bakımları (bugünden önceye yazılmaz). */
    static List<CalendarEntry> planned(PlantWithPlan item, double latitude, LocalDate today, LocalDate from, LocalDate to) {
        Plant plant = item.plant();
        List<CalendarEntry> result = new ArrayList<>();

        LocalDate watering = item.plan().nextWatering();
        boolean overdue = item.plan().overdue();
        while (!watering.isAfter(to)) {
            if (!watering.isBefore(from) && !watering.isBefore(today)) {
                result.add(new CalendarEntry(watering, plant.getId(), plant.getName(), CareType.WATERED,
                        overdue ? EntryStatus.OVERDUE : EntryStatus.PLANNED));
            }
            overdue = false;
            watering = watering.plusDays(Season.of(watering, latitude).adjust(plant.getWateringIntervalDays()));
        }

        if (item.fertilizing() != null && plant.getFertilizingIntervalDays() != null) {
            LocalDate fertilizing = item.fertilizing().nextFertilizing();
            boolean late = plant.getLastFertilized() != null
                    && plant.getLastFertilized().plusDays(plant.getFertilizingIntervalDays()).isBefore(today);
            while (!fertilizing.isAfter(to)) {
                if (!fertilizing.isBefore(from) && !fertilizing.isBefore(today)) {
                    result.add(new CalendarEntry(fertilizing, plant.getId(), plant.getName(), CareType.FERTILIZED,
                            late ? EntryStatus.OVERDUE : EntryStatus.PLANNED));
                }
                late = false;
                fertilizing = fertilizing.plusDays(plant.getFertilizingIntervalDays());
            }
        }
        return result;
    }
}
