package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.model.WateringPlan;
import com.yesilim.repository.PlantRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class PlantService {

    private final PlantRepository repository;
    private final WeatherService weatherService;
    private final WateringScheduler scheduler;
    private final Clock clock;

    public PlantService(PlantRepository repository, WeatherService weatherService,
                        WateringScheduler scheduler, Clock clock) {
        this.repository = repository;
        this.weatherService = weatherService;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    public record PlantWithPlan(Plant plant, WateringPlan plan) {
    }

    public List<PlantWithPlan> listWithPlans() {
        List<DailyWeather> forecast = weatherService.getForecast();
        LocalDate today = LocalDate.now(clock);
        return repository.findAll().stream()
                .map(p -> new PlantWithPlan(p, scheduler.plan(p, forecast, today)))
                .toList();
    }

    public Plant get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Bitki bulunamadı: " + id));
    }

    public Plant save(Plant plant) {
        return repository.save(plant);
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }

    /** "Suladım" butonu: son sulama tarihini bugüne çeker. */
    public Plant markWatered(Long id) {
        Plant plant = get(id);
        plant.setLastWatered(LocalDate.now(clock));
        return repository.save(plant);
    }
}
