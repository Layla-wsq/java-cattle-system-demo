package com.chmsts.repository;

import com.chmsts.entity.DeliveryRecord;
import com.chmsts.enums.MeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, Long> {

    Optional<DeliveryRecord> findByDeliveryNo(String deliveryNo);

    Optional<DeliveryRecord> findFirstByMeatBatchId(Long meatBatchId);

    List<DeliveryRecord> findAllByOrderByDispatchTimeDescIdDesc();

    List<DeliveryRecord> findByStatusOrderByDispatchTimeDesc(MeatStatus status);

    List<DeliveryRecord> findByMerchantIdOrderByDispatchTimeDesc(Long merchantId);

    long countByStatus(MeatStatus status);
}
