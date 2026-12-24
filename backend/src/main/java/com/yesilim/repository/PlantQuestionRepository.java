package com.yesilim.repository;

import com.yesilim.model.PlantQuestion;
import com.yesilim.repository.projection.ResponseTimes;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PlantQuestionRepository extends JpaRepository<PlantQuestion, Long> {

    @Query("""
            select q from PlantQuestion q join fetch q.plant p left join fetch q.gardener
            where p.owner.id = :ownerId order by q.createdAt desc, q.id desc
            """)
    List<PlantQuestion> findForOwner(@Param("ownerId") Long ownerId);

    Optional<PlantQuestion> findByIdAndPlantOwnerId(Long id, Long ownerId);

    boolean existsByPlantIdAndAnsweredAtIsNull(Long plantId);

    /** Yanıt bekleyenler; en uzun bekleyen önce. */
    @Query("""
            select q from PlantQuestion q join fetch q.plant p join fetch p.owner
            where q.answeredAt is null order by q.createdAt, q.id
            """)
    List<PlantQuestion> findOpen();

    @Query("""
            select q from PlantQuestion q join fetch q.plant p join fetch p.owner left join fetch q.gardener
            where q.answeredAt is not null order by q.answeredAt desc, q.id desc
            """)
    List<PlantQuestion> findAnswered(Pageable limit);

    /** İki bahçıvan aynı soruyu aynı anda yanıtlayamasın diye kayıt kilitlenir. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from PlantQuestion q where q.id = :id")
    Optional<PlantQuestion> findForUpdate(@Param("id") Long id);

    long countByAnsweredAtIsNull();

    @Query("select new com.yesilim.repository.projection.ResponseTimes(q.createdAt, q.answeredAt) from PlantQuestion q"
            + " where q.answeredAt >= :since")
    List<ResponseTimes> responseTimesSince(@Param("since") Instant since);
}
