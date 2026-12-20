package com.yesilim.repository;

import com.yesilim.model.Plant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Tüm sorgular sahibe göre filtrelenir; bir kullanıcı başkasının bitkisine erişemez. */
public interface PlantRepository extends JpaRepository<Plant, Long> {

    List<Plant> findAllByOwnerIdOrderByNameAsc(Long ownerId);

    Optional<Plant> findByIdAndOwnerId(Long id, Long ownerId);
}
