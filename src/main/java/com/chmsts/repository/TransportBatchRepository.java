package com.chmsts.repository;

import com.chmsts.entity.TransportBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TransportBatchRepository extends JpaRepository<TransportBatch, Long> {

    Optional<TransportBatch> findByBatchNo(String batchNo);

    List<TransportBatch> findAllByOrderByArriveTimeDesc();

    List<TransportBatch> findBySupplierIdOrderByArriveTimeDesc(Long supplierId);

    @Query("select b.id, count(c) from TransportBatch b left join Cattle c on c.transportBatch = b group by b.id")
    List<Object[]> countCattlePerBatch();

    @Query("select count(c) from Cattle c where c.transportBatch.id = :batchId")
    long countCattle(@Param("batchId") Long batchId);
}
