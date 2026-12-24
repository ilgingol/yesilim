package com.yesilim.repository;

import com.yesilim.model.Plant;
import com.yesilim.repository.projection.HealthCount;
import com.yesilim.repository.projection.OwnerCount;
import com.yesilim.repository.projection.SpeciesUsage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Kullanıcı işlemlerindeki tüm sorgular sahibe göre filtrelenir; bir kullanıcı başkasının bitkisine erişemez.
 * Toplu sayımlar yalnızca yönetici özetinde kullanılır ve bitki içeriği değil yalnızca sayı döner.
 */
public interface PlantRepository extends JpaRepository<Plant, Long> {

    List<Plant> findAllByOwnerIdOrderByNameAsc(Long ownerId);

    Optional<Plant> findByIdAndOwnerId(Long id, Long ownerId);

    long countBySpeciesId(Long speciesId);

    @Query("select new com.yesilim.repository.projection.OwnerCount(p.owner.id, count(p)) from Plant p group by p.owner.id")
    List<OwnerCount> countByOwner();

    @Query("""
            select new com.yesilim.repository.projection.SpeciesUsage(p.speciesId, count(p)) from Plant p
            where p.speciesId is not null group by p.speciesId order by count(p) desc, p.speciesId
            """)
    List<SpeciesUsage> mostUsedSpecies(Pageable limit);

    @Query("select new com.yesilim.repository.projection.HealthCount(p.health, count(p)) from Plant p group by p.health")
    List<HealthCount> countByHealth();
}
