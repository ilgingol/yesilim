package com.yesilim.service;

import com.yesilim.catalog.CatalogService;
import com.yesilim.catalog.InvalidFieldException;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.DailyWeather;
import com.yesilim.model.Location;
import com.yesilim.model.Plant;
import com.yesilim.repository.CareEventRepository;
import com.yesilim.repository.PlantRepository;
import com.yesilim.user.AppUser;
import com.yesilim.user.UserRepository;
import com.yesilim.weather.WeatherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlantServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private static final long OWNER_ID = 7L;
    private static final long OTHER_USER_ID = 8L;

    @Mock
    private PlantRepository repository;
    @Mock
    private CareEventRepository careEventRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WeatherService weatherService;
    @Mock
    private CatalogService catalogService;

    private PlantService service;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new PlantService(repository, careEventRepository, userRepository, weatherService, new WateringScheduler(),
                new FertilizingScheduler(), catalogService, fixed);
    }

    @Test
    void markWateredSetsLastWateredToToday() {
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY.minusDays(4));
        when(repository.findByIdAndOwnerId(1L, OWNER_ID)).thenReturn(Optional.of(plant));

        Plant result = service.markWatered(OWNER_ID, 1L);

        assertThat(result.getLastWatered()).isEqualTo(TODAY);
    }

    @Test
    void markWateredRecordsCareEvent() {
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY.minusDays(4));
        when(repository.findByIdAndOwnerId(1L, OWNER_ID)).thenReturn(Optional.of(plant));

        service.markWatered(OWNER_ID, 1L);

        ArgumentCaptor<CareEvent> saved = ArgumentCaptor.forClass(CareEvent.class);
        verify(careEventRepository).save(saved.capture());
        assertThat(saved.getValue().getType()).isEqualTo(CareType.WATERED);
        assertThat(saved.getValue().getOccurredOn()).isEqualTo(TODAY);
        assertThat(saved.getValue().getPlant()).isSameAs(plant);
    }

    @Test
    void repeatedCareOnSameDayIsRecordedOnce() {
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY.minusDays(4));
        when(repository.findByIdAndOwnerId(1L, OWNER_ID)).thenReturn(Optional.of(plant));
        when(careEventRepository.existsByPlantIdAndTypeAndOccurredOn(any(), any(), any())).thenReturn(true);

        service.markFertilized(OWNER_ID, 1L);

        assertThat(plant.getLastFertilized()).isEqualTo(TODAY);
        verify(careEventRepository, never()).save(any());
    }

    @Test
    void unknownCatalogSpeciesIsRejected() {
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY);
        plant.setSpeciesId(999L);
        when(catalogService.exists(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(OWNER_ID, plant))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessageContaining("Katalogda");
        verify(repository, never()).save(any());
    }

    @Test
    void historyOfOtherUsersPlantIsTreatedAsMissing() {
        when(repository.findByIdAndOwnerId(1L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.history(OTHER_USER_ID, 1L)).isInstanceOf(NoSuchElementException.class);
        verifyNoInteractions(careEventRepository);
    }

    @Test
    void getThrowsWhenPlantMissing() {
        when(repository.findByIdAndOwnerId(99L, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(OWNER_ID, 99L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("99");
    }

    @Test
    void otherUsersPlantIsTreatedAsMissing() {
        when(repository.findByIdAndOwnerId(1L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(OTHER_USER_ID, 1L)).isInstanceOf(NoSuchElementException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void createAssignsOwnerAndIgnoresClientId() {
        AppUser owner = new AppUser("ayse@ornek.com", "hash", "Ayşe", Instant.EPOCH);
        when(userRepository.getReferenceById(OWNER_ID)).thenReturn(owner);
        when(repository.save(any(Plant.class))).thenAnswer(inv -> inv.getArgument(0));
        Plant plant = new Plant("Fesleğen", null, 2, false, TODAY);
        plant.setId(42L);

        Plant saved = service.create(OWNER_ID, plant);

        assertThat(saved.getId()).isNull();
        assertThat(saved.getOwner()).isSameAs(owner);
    }

    @Test
    void updateCopiesEditableFieldsOnly() {
        AppUser owner = new AppUser("ayse@ornek.com", "hash", "Ayşe", Instant.EPOCH);
        Plant existing = new Plant("Fesleğen", null, 2, false, TODAY.minusDays(1));
        existing.setId(1L);
        existing.setOwner(owner);
        when(repository.findByIdAndOwnerId(1L, OWNER_ID)).thenReturn(Optional.of(existing));
        Plant changes = new Plant("Mor fesleğen", "Ocimum", 3, true, TODAY);
        changes.setId(999L);

        Plant updated = service.update(OWNER_ID, 1L, changes);

        assertThat(updated.getId()).isEqualTo(1L);
        assertThat(updated.getOwner()).isSameAs(owner);
        assertThat(updated.getName()).isEqualTo("Mor fesleğen");
        assertThat(updated.getWateringIntervalDays()).isEqualTo(3);
        assertThat(updated.isOutdoor()).isTrue();
    }

    @Test
    void listWithPlansUsesForecast() {
        Plant outdoor = new Plant("Domates", null, 2, true, TODAY);
        when(repository.findAllByOwnerIdOrderByNameAsc(OWNER_ID)).thenReturn(List.of(outdoor));
        Location ankara = new Location("Ankara", 39.92, 32.85);
        AppUser owner = new AppUser("ayse@ornek.com", "hash", "Ayşe", Instant.EPOCH);
        owner.changeLocation(ankara);
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(weatherService.getForecast(ankara)).thenReturn(List.of(new DailyWeather(TODAY.plusDays(2), 22, 15)));

        List<PlantService.PlantWithPlan> result = service.listWithPlans(OWNER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).plan().nextWatering()).isEqualTo(TODAY.plusDays(3));
        assertThat(result.get(0).fertilizing()).isNull();
    }

    @Test
    void forecastFallsBackToDefaultLocationWhenUserIsMissing() {
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.empty());
        when(weatherService.getForecast(Location.DEFAULT)).thenReturn(List.of());

        assertThat(service.forecast(OWNER_ID)).isEmpty();
    }

    @Test
    void markFertilizedSetsLastFertilizedToToday() {
        Plant plant = new Plant("Limon", null, 3, false, TODAY);
        plant.setFertilizingIntervalDays(30);
        when(repository.findByIdAndOwnerId(1L, OWNER_ID)).thenReturn(Optional.of(plant));

        assertThat(service.markFertilized(OWNER_ID, 1L).getLastFertilized()).isEqualTo(TODAY);
    }

    @Test
    void listWithPlansSkipsWeatherCallWhenUserHasNoPlants() {
        when(repository.findAllByOwnerIdOrderByNameAsc(OWNER_ID)).thenReturn(List.of());

        assertThat(service.listWithPlans(OWNER_ID)).isEmpty();
        verifyNoInteractions(weatherService);
    }
}
