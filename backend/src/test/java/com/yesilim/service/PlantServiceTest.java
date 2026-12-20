package com.yesilim.service;

import com.yesilim.model.DailyWeather;
import com.yesilim.model.Plant;
import com.yesilim.repository.PlantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlantServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);

    @Mock
    private PlantRepository repository;
    @Mock
    private WeatherService weatherService;

    private PlantService service;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new PlantService(repository, weatherService, new WateringScheduler(), fixed);
    }

    @Test
    void markWateredSetsLastWateredToToday() {
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY.minusDays(4));
        when(repository.findById(1L)).thenReturn(Optional.of(plant));
        when(repository.save(any(Plant.class))).thenAnswer(inv -> inv.getArgument(0));

        Plant result = service.markWatered(1L);

        assertThat(result.getLastWatered()).isEqualTo(TODAY);
        verify(repository).save(plant);
    }

    @Test
    void getThrowsWhenPlantMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("99");
    }

    @Test
    void listWithPlansUsesForecast() {
        Plant outdoor = new Plant("Domates", null, 2, true, TODAY);
        when(repository.findAll()).thenReturn(List.of(outdoor));
        when(weatherService.getForecast()).thenReturn(List.of(new DailyWeather(TODAY.plusDays(2), 22, 15)));

        List<PlantService.PlantWithPlan> result = service.listWithPlans();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).plan().nextWatering()).isEqualTo(TODAY.plusDays(3));
    }
}
