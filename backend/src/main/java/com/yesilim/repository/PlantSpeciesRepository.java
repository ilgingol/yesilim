package com.yesilim.repository;

import com.yesilim.model.PlantSpecies;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlantSpeciesRepository extends JpaRepository<PlantSpecies, Long> {

    boolean existsBySlug(String slug);
}
