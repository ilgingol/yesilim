package com.yesilim.repository;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.repository.projection.OwnerLastCare;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface CareEventRepository extends JpaRepository<CareEvent, Long> {

    long countByTypeAndOccurredOnGreaterThanEqual(CareType type, LocalDate since);

    /** Verilen tarihten bu yana en az bir bakım kaydı giren kullanıcı sayısı. */
    @Query("select count(distinct e.plant.owner.id) from CareEvent e where e.occurredOn >= :since")
    long countActiveOwnersSince(@Param("since") LocalDate since);

    @Query("select new com.yesilim.repository.projection.OwnerLastCare(e.plant.owner.id, max(e.occurredOn)) from CareEvent e"
            + " group by e.plant.owner.id")
    List<OwnerLastCare> lastCareByOwner();

    /** En yeni işlemler önce; geçmiş ekranı için son 50 kayıt yeterlidir. */
    List<CareEvent> findTop50ByPlantIdOrderByOccurredOnDescIdDesc(Long plantId);

    boolean existsByPlantIdAndTypeAndOccurredOn(Long plantId, CareType type, LocalDate occurredOn);

    /** Kullanıcının tüm bitkilerinin verilen tarih aralığındaki (iki uç dahil) bakım kayıtları; bitkiyle birlikte yüklenir. */
    @Query("""
            select e from CareEvent e join fetch e.plant p
            where p.owner.id = :ownerId and e.occurredOn between :from and :to
            order by e.occurredOn, e.id
            """)
    List<CareEvent> findForOwnerBetween(@Param("ownerId") Long ownerId, @Param("from") LocalDate from,
                                        @Param("to") LocalDate to);
}
