package com.chmsts.repository;

import com.chmsts.entity.MeatBatch;
import com.chmsts.enums.MeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MeatBatchRepository extends JpaRepository<MeatBatch, Long> {

    Optional<MeatBatch> findByBatchNo(String batchNo);

    List<MeatBatch> findAllByOrderBySplitTimeDescIdDesc();

    List<MeatBatch> findByCattleIdOrderBySplitTimeAsc(Long cattleId);

    List<MeatBatch> findBySlaughterRecordIdOrderByCutTypeAsc(Long slaughterRecordId);

    List<MeatBatch> findByStatusOrderBySplitTimeDesc(MeatStatus status);

    List<MeatBatch> findByMerchantIdOrderBySplitTimeDesc(Long merchantId);

    long countByStatus(MeatStatus status);

    long countByCattleId(Long cattleId);

    /** 某条屠宰记录已分割的总重量 */
    @Query("select coalesce(sum(m.weightKg), 0) from MeatBatch m where m.slaughterRecord.id = :slaughterId")
    BigDecimal sumWeightBySlaughter(@Param("slaughterId") Long slaughterId);

    @Query("select coalesce(sum(m.weightKg), 0) from MeatBatch m")
    BigDecimal sumAllWeight();

    @Query("select m.merchant.name, count(m), coalesce(sum(m.weightKg), 0) from MeatBatch m where m.merchant is not null group by m.merchant.id, m.merchant.name")
    List<Object[]> countGroupByMerchant();

    @Query("select m.cutType, count(m), coalesce(sum(m.weightKg), 0) from MeatBatch m group by m.cutType")
    List<Object[]> countGroupByCut();

    @Query("select coalesce(sum(m.weightKg), 0) from MeatBatch m where m.orderItem.order.id = :orderId")
    BigDecimal sumWeightByOrder(@Param("orderId") Long orderId);

    @Query("select m.batchNo from MeatBatch m where m.slaughterRecord.id = :slaughterId")
    List<String> findBatchNosBySlaughter(@Param("slaughterId") Long slaughterId);
}
