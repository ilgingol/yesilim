package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.FertilizingPlan;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.model.WateringPlan;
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
    private final UserRepository userRepository;
    private final WeatherService weatherService;
    private final WateringScheduler wateringScheduler;
    private final FertilizingScheduler fertilizingScheduler;
    private final Clock clock;

    public PlantService(PlantRepository repository, UserRepository userRepository, WeatherService weatherService,
                        WateringScheduler wateringScheduler, FertilizingScheduler fertilizingScheduler, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.weatherService = weatherService;
        this.wateringScheduler = wateringScheduler;
        this.fertilizingScheduler = fertilizingScheduler;
        this.clock = clock;
    }

    /**
     * Bitki ve hesaplanan bakım planları.
     *
     * @param fertilizing gübreleme aralığı tanımlı değilse {@code null}
     */
    public record PlantWithPlan(Plant plant, WateringPlan plan, FertilizingPlan fertilizing) {
    }

    @Transactional(readOnly = true)
    public List<PlantWithPlan> listWithPlans(long ownerId) {
        List<Plant> plants = repository.findAllByOwnerIdOrderByNameAsc(ownerId);
        if (plants.isEmpty()) {
            return List.of();
        }
        List<DailyWeather> forecast = forecast(ownerId);
        LocalDate today = LocalDate.now(clock);
        return plants.stream()
                .map(p -> new PlantWithPlan(p,
                        wateringScheduler.plan(p, forecast, today),
                        fertilizingScheduler.plan(p, forecast, today).orElse(null)))
                .toList();
    }

    /** Kullanıcının konumu için günlük hava tahmini. */
    @Transactional(readOnly = true)
    public List<DailyWeather> forecast(long ownerId) {
        Location location = userRepository.findById(ownerId).map(AppUser::getLocation).orElse(Location.DEFAULT);
        return weatherService.getForecast(location);
    }

    @Transactional(readOnly = true)
    public Plant get(long ownerId, Long id) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new NoSuchElementException("Bitki bulunamadı: " + id));
    }

    /** Yeni bitki oluşturur; istemcinin gönderdiği kimlik dikkate alınmaz. */
    public Plant create(long ownerId, Plant plant) {
        plant.setId(null);
        plant.setOwner(userRepository.getReferenceById(ownerId));
        return repository.save(plant);
    }

    /** Kullanıcının kendi bitkisini günceller. */
    public Plant update(long ownerId, Long id, Plant changes) {
        Plant existing = get(ownerId, id);
        existing.updateFrom(changes);
        return existing;
    }

    public void delete(long ownerId, Long id) {
        repository.delete(get(ownerId, id));
    }

    /** "Suladım" işlemi: son sulama tarihini bugüne çeker. */
    public Plant markWatered(long ownerId, Long id) {
        Plant plant = get(ownerId, id);
        plant.setLastWatered(LocalDate.now(clock));
        return plant;
    }

    /** "Gübreledim" işlemi: son gübreleme tarihini bugüne çeker. */
    public Plant markFertilized(long ownerId, Long id) {
        Plant plant = get(ownerId, id);
        plant.setLastFertilized(LocalDate.now(clock));
        return plant;
    }
}
