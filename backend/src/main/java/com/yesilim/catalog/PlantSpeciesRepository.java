package com.yesilim.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlantSpeciesRepository extends JpaRepository<PlantSpecies, Long> {

    boolean existsBySlug(String slug);
}
