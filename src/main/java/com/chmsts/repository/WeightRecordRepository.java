package com.chmsts.repository;

import com.chmsts.entity.WeightRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WeightRecordRepository extends JpaRepository<WeightRecord, Long> {

    List<WeightRecord> findByCattleIdOrderByRecordTimeDescIdDesc(Long cattleId);

    WeightRecord findFirstByCattleIdOrderByRecordTimeDescIdDesc(Long cattleId);

    boolean existsByCattleId(Long cattleId);
}
