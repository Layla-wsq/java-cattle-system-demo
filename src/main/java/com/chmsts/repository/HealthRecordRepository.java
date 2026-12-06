package com.chmsts.repository;

import com.chmsts.entity.HealthRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HealthRecordRepository extends JpaRepository<HealthRecord, Long> {

    List<HealthRecord> findByCattleIdOrderByRecordTimeDescIdDesc(Long cattleId);

    long countByCattleId(Long cattleId);

    boolean existsByCattleId(Long cattleId);

    List<HealthRecord> findAllByOrderByRecordTimeDesc();
}
