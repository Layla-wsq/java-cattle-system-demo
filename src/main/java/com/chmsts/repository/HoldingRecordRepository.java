package com.chmsts.repository;

import com.chmsts.entity.HoldingRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface HoldingRecordRepository extends JpaRepository<HoldingRecord, Long> {

    List<HoldingRecord> findByCattleIdOrderByRecordDateDescIdDesc(Long cattleId);

    long countByCattleId(Long cattleId);

    boolean existsByCattleId(Long cattleId);

    @Query("select count(r) from HoldingRecord r where r.recordDate = :date")
    long countByRecordDate(@Param("date") LocalDate date);

    @Query("""
            select coalesce(sum(r.feedCost) + sum(r.careCost) + sum(r.otherCost), 0)
            from HoldingRecord r where r.cattle.id = :cattleId
            """)
    BigDecimal sumTotalCostByCattle(@Param("cattleId") Long cattleId);

    @Query("""
            select coalesce(sum(r.feedCost) + sum(r.careCost) + sum(r.otherCost), 0)
            from HoldingRecord r
            """)
    BigDecimal sumTotalCost();

    @Query("""
            select r.recordDate, sum(r.feedCost) + sum(r.careCost) + sum(r.otherCost)
            from HoldingRecord r group by r.recordDate order by r.recordDate
            """)
    List<Object[]> sumCostGroupByDate();

    @Query("select min(r.recordDate) from HoldingRecord r where r.cattle.id = :cattleId")
    LocalDate findFirstRecordDate(@Param("cattleId") Long cattleId);
}
