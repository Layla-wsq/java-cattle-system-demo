package com.chmsts.repository;

import com.chmsts.entity.SupplyOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface SupplyOrderItemRepository extends JpaRepository<SupplyOrderItem, Long> {

    List<SupplyOrderItem> findByOrderIdOrderByIdAsc(Long orderId);

    @Query("""
            select coalesce(sum(m.weightKg * m.unitPrice), 0) from MeatBatch m
            where m.orderItem.order.id = :orderId
            """)
    BigDecimal sumFulfilledAmount(@Param("orderId") Long orderId);

    @Query("select count(m) from MeatBatch m where m.orderItem.id = :itemId")
    long countMeatBatchByItem(@Param("itemId") Long itemId);
}
