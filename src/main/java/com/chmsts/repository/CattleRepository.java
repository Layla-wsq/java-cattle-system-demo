package com.chmsts.repository;

import com.chmsts.entity.Cattle;
import com.chmsts.enums.CattleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CattleRepository extends JpaRepository<Cattle, Long>, JpaSpecificationExecutor<Cattle> {

    Optional<Cattle> findByCattleNo(String cattleNo);

    Optional<Cattle> findByEarTag(String earTag);

    boolean existsByCattleNo(String cattleNo);

    boolean existsByEarTag(String earTag);

    long countByStatus(CattleStatus status);

    List<Cattle> findByStatusOrderByArrivalTimeAsc(CattleStatus status);

    List<Cattle> findByPenIdAndStatusNotOrderByCattleNoAsc(Long penId, CattleStatus status);

    List<Cattle> findByPenId(Long penId);

    List<Cattle> findByTransportBatchIdOrderByCattleNoAsc(Long transportBatchId);

    @Query("select c.status, count(c) from Cattle c group by c.status")
    List<Object[]> countGroupByStatus();

    @Query("select c.originProvince, count(c) from Cattle c group by c.originProvince order by count(c) desc")
    List<Object[]> countGroupByOriginProvince();

    @Query("select c.breed, count(c) from Cattle c group by c.breed order by count(c) desc")
    List<Object[]> countGroupByBreed();

    @Query("select c.arrivalTime from Cattle c")
    List<LocalDateTime> findAllArrivalTimes();

    @Query("select max(c.id) from Cattle c")
    Long findMaxId();

    @Query("select c from Cattle c where c.id = :id")
    Optional<Cattle> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select count(c) from Cattle c
            where c.status = com.chmsts.enums.CattleStatus.SLAUGHTERED
              and c.updatedAt >= :from
            """)
    long countSlaughteredSince(@Param("from") LocalDateTime from);

    @Query("select count(c) from Cattle c where c.arrivalTime >= :from and c.arrivalTime < :to")
    long countArrivalsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(c.purchasePrice), 0) from Cattle c")
    java.math.BigDecimal sumPurchasePrice();

    @Query("select c.arrivalTime from Cattle c where c.arrivalTime >= :from and c.arrivalTime < :to")
    List<LocalDateTime> findArrivalTimesBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
