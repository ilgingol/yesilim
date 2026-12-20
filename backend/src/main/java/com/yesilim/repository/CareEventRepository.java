package com.yesilim.repository;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface CareEventRepository extends JpaRepository<CareEvent, Long> {

    /** En yeni işlemler önce; geçmiş ekranı için son 50 kayıt yeterlidir. */
    List<CareEvent> findTop50ByPlantIdOrderByOccurredOnDescIdDesc(Long plantId);

    boolean existsByPlantIdAndTypeAndOccurredOn(Long plantId, CareType type, LocalDate occurredOn);
}
