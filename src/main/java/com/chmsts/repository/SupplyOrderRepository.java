package com.chmsts.repository;

import com.chmsts.entity.SupplyOrder;
import com.chmsts.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplyOrderRepository extends JpaRepository<SupplyOrder, Long> {

    Optional<SupplyOrder> findByOrderNo(String orderNo);

    List<SupplyOrder> findAllByOrderByOrderTimeDescIdDesc();

    List<SupplyOrder> findByMerchantIdOrderByOrderTimeDesc(Long merchantId);

    List<SupplyOrder> findByStatusOrderByOrderTimeDesc(OrderStatus status);

    long countByStatus(OrderStatus status);
}
