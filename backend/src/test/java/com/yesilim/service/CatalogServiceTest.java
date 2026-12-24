package com.yesilim.service;

import com.yesilim.dto.request.SpeciesRequest;
import com.yesilim.exception.SpeciesInUseException;
import com.yesilim.model.Difficulty;
import com.yesilim.model.LightLevel;
import com.yesilim.model.PlantCategory;
import com.yesilim.model.PlantSpecies;
import com.yesilim.repository.PlantRepository;
import com.yesilim.repository.PlantSpeciesRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogServiceTest {

    private final PlantSpeciesRepository repository = mock(PlantSpeciesRepository.class);
    private final PlantRepository plantRepository = mock(PlantRepository.class);
    private final CatalogService service = new CatalogService(repository, plantRepository);

    private static SpeciesRequest request(String name) {
        return new SpeciesRequest(name, "Hibiscus rosa-sinensis", PlantCategory.FLOWERING, 4, 21,
                LightLevel.BRIGHT, Difficulty.MEDIUM, false, true, "İpucu");
    }

    @ParameterizedTest
    @CsvSource({
            "Çin Gülü, cin-gulu",
            "  Işıklı  Şemsiye ağacı , isikli-semsiye-agaci",
            "Fragaria × ananassa, fragaria-ananassa",
            "!!!, tur",
    })
    void slugIsAsciiAndReadable(String name, String slug) {
        assertThat(CatalogService.slugify(name)).isEqualTo(slug);
    }

    @Test
    void takenSlugGetsANumber() {
        when(repository.findAll()).thenReturn(List.of());
        when(repository.existsBySlug("cin-gulu")).thenReturn(true);
        when(repository.existsBySlug("cin-gulu-2")).thenReturn(false);
        when(repository.save(any(PlantSpecies.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(request(" Çin gülü ")).getSlug()).isEqualTo("cin-gulu-2");
    }

    @Test
    void speciesWithPlantsIsNotDeleted() {
        PlantSpecies species = new PlantSpecies("cin-gulu", request("Çin gülü"));
        when(repository.findById(5L)).thenReturn(Optional.of(species));
        when(plantRepository.countBySpeciesId(5L)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(SpeciesInUseException.class)
                .hasMessageContaining("3 bitki");
        verify(repository, never()).delete(any());
    }

    @Test
    void versionChangesWhenContentChanges() {
        PlantSpecies species = new PlantSpecies("cin-gulu", request("Çin gülü"));
        org.springframework.test.util.ReflectionTestUtils.setField(species, "id", 1000L);
        when(repository.findAll()).thenReturn(List.of(species));
        String before = service.version();

        species.apply(request("Çin gülü (Hibiskus)"));

        assertThat(service.version()).isNotEqualTo(before);
    }
}
