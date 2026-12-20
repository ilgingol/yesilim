package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.model.WateringPlan;
import com.yesilim.repository.PlantRepository;
import com.yesilim.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Bitki işlemleri. Her işlem, işlemi yapan kullanıcının kimliğiyle çağrılır.
 * Başka bir kullanıcının bitkisine erişim, kaydın varlığını belli etmemek için
 * "bulunamadı" olarak yanıtlanır.
 */
@Service
@Transactional
public class PlantService {

    private final PlantRepository repository;
    private final UserRepository userRepository;
    private final WeatherService weatherService;
    private final WateringScheduler scheduler;
    private final Clock clock;

    public PlantService(PlantRepository repository, UserRepository userRepository, WeatherService weatherService,
                        WateringScheduler scheduler, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.weatherService = weatherService;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    public record PlantWithPlan(Plant plant, WateringPlan plan) {
    }

    @Transactional(readOnly = true)
    public List<PlantWithPlan> listWithPlans(long ownerId) {
        List<Plant> plants = repository.findAllByOwnerIdOrderByNameAsc(ownerId);
        if (plants.isEmpty()) {
            return List.of();
        }
        List<DailyWeather> forecast = weatherService.getForecast();
        LocalDate today = LocalDate.now(clock);
        return plants.stream()
                .map(p -> new PlantWithPlan(p, scheduler.plan(p, forecast, today)))
                .toList();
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
}
