package com.yesilim.repository;

import com.yesilim.model.PlantNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PlantNoteRepository extends JpaRepository<PlantNote, Long> {

    /** En yeni not önce; günlük ekranı için son 50 not yeterlidir. */
    List<PlantNote> findTop50ByPlantIdOrderByCreatedAtDescIdDesc(Long plantId);

    Optional<PlantNote> findByIdAndPlantId(Long id, Long plantId);

    long countByPlantOwnerIdAndCreatedAtGreaterThanEqual(Long ownerId, Instant since);
}
