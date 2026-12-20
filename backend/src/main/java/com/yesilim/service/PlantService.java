package com.yesilim.service;

import com.yesilim.catalog.CatalogService;
import com.yesilim.catalog.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.Season;
import com.yesilim.model.WateringPlan;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantRepository;
import com.yesilim.user.AppUser;
import com.yesilim.user.UserRepository;
import com.yesilim.weather.WeatherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Bitki işlemleri. Her işlem, işlemi yapan kullanıcının kimliğiyle çağrılır.
 * Başka bir kullanıcının bitkisine erişim, kaydın varlığını belli etmemek için
 * "bulunamadı" olarak yanıtlanır. Hava tahmini kullanıcının seçtiği konuma göre alınır.
 */
@Service
@Transactional
public class PlantService {

    private final PlantRepository repository;
    private final CareEventRepository careEventRepository;
    private final UserRepository userRepository;
    private final WeatherService weatherService;
    private final WateringScheduler wateringScheduler;
    private final FertilizingScheduler fertilizingScheduler;
    private final CatalogService catalogService;
    private final Clock clock;

    public PlantService(PlantRepository repository, CareEventRepository careEventRepository, UserRepository userRepository,
                        WeatherService weatherService, WateringScheduler wateringScheduler,
                        FertilizingScheduler fertilizingScheduler, CatalogService catalogService, Clock clock) {
        this.repository = repository;
        this.careEventRepository = careEventRepository;
        this.userRepository = userRepository;
        this.weatherService = weatherService;
        this.wateringScheduler = wateringScheduler;
        this.fertilizingScheduler = fertilizingScheduler;
        this.catalogService = catalogService;
        this.clock = clock;
    }

    /**
     * Bitki ve hesaplanan bakım planları.
     *
     * @param fertilizing gübreleme aralığı tanımlı değilse {@code null}
     */
    public record PlantWithPlan(Plant plant, WateringPlan plan, FertilizingPlan fertilizing) {
    }

    /** Kullanıcının konumu, mevsim, hava tahmini ve bitkilerinin bakım planları; tek hava sorgusuyla hesaplanır. */
    public record Overview(Location location, Season season, List<DailyWeather> forecast, List<PlantWithPlan> plants) {
    }

    @Transactional(readOnly = true)
    public Overview overview(long ownerId) {
        Location location = locationOf(ownerId);
        List<Plant> plants = repository.findAllByOwnerIdOrderByNameAsc(ownerId);
        List<DailyWeather> forecast = weatherService.getForecast(location);
        LocalDate today = LocalDate.now(clock);
        Season season = Season.of(today, location.latitude());
        List<PlantWithPlan> plans = plants.stream()
                .map(p -> new PlantWithPlan(p,
                        wateringScheduler.plan(p, forecast, today, season),
                        fertilizingScheduler.plan(p, forecast, today).orElse(null)))
                .toList();
        return new Overview(location, season, forecast, plans);
    }

    @Transactional(readOnly = true)
    public List<PlantWithPlan> listWithPlans(long ownerId) {
        if (repository.findAllByOwnerIdOrderByNameAsc(ownerId).isEmpty()) {
            return List.of(); // Bitkisi olmayan kullanıcı için hava servisine gidilmez.
        }
        return overview(ownerId).plants();
    }

    /** Kullanıcının konumu için günlük hava tahmini. */
    @Transactional(readOnly = true)
    public List<DailyWeather> forecast(long ownerId) {
        return weatherService.getForecast(locationOf(ownerId));
    }

    private Location locationOf(long ownerId) {
        return userRepository.findById(ownerId).map(AppUser::getLocation).orElse(Location.DEFAULT);
    }

    @Transactional(readOnly = true)
    public Plant get(long ownerId, Long id) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new NoSuchElementException("Bitki bulunamadı: " + id));
    }

    /** Bitkinin bakım geçmişi, en yeni işlem önce. */
    @Transactional(readOnly = true)
    public List<CareEvent> history(long ownerId, Long id) {
        Plant plant = get(ownerId, id);
        return careEventRepository.findTop50ByPlantIdOrderByOccurredOnDescIdDesc(plant.getId());
    }

    /** Yeni bitki oluşturur; istemcinin gönderdiği kimlik dikkate alınmaz. */
    public Plant create(long ownerId, Plant plant) {
        requireKnownSpecies(plant);
        plant.setId(null);
        plant.setOwner(userRepository.getReferenceById(ownerId));
        return repository.save(plant);
    }

    /** Kullanıcının kendi bitkisini günceller. */
    public Plant update(long ownerId, Long id, Plant changes) {
        requireKnownSpecies(changes);
        Plant existing = get(ownerId, id);
        existing.updateFrom(changes);
        return existing;
    }

    private void requireKnownSpecies(Plant plant) {
        if (plant.getSpeciesId() != null && !catalogService.exists(plant.getSpeciesId())) {
            throw new InvalidFieldException("speciesId", "Katalogda böyle bir bitki türü yok");
        }
    }

    public void delete(long ownerId, Long id) {
        repository.delete(get(ownerId, id));
    }

    /** "Suladım" işlemi: son sulama tarihini bugüne çeker ve geçmişe kaydeder. */
    public Plant markWatered(long ownerId, Long id) {
        Plant plant = get(ownerId, id);
        LocalDate today = LocalDate.now(clock);
        plant.setLastWatered(today);
        record(plant, CareType.WATERED, today);
        return plant;
    }

    /** "Gübreledim" işlemi: son gübreleme tarihini bugüne çeker ve geçmişe kaydeder. */
    public Plant markFertilized(long ownerId, Long id) {
        Plant plant = get(ownerId, id);
        LocalDate today = LocalDate.now(clock);
        plant.setLastFertilized(today);
        record(plant, CareType.FERTILIZED, today);
        return plant;
    }

    /** Aynı gün aynı işlem tekrarlanırsa ikinci kayıt oluşturulmaz (V5'teki benzersizlik kısıtıyla da korunur). */
    private void record(Plant plant, CareType type, LocalDate day) {
        if (!careEventRepository.existsByPlantIdAndTypeAndOccurredOn(plant.getId(), type, day)) {
            careEventRepository.save(new CareEvent(plant, type, day, clock.instant()));
        }
    }
}
